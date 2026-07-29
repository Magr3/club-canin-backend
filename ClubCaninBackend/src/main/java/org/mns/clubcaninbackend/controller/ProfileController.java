package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.validation.Valid;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dto.ChangePasswordRequest;
import org.mns.clubcaninbackend.dto.ProfileResponse;
import org.mns.clubcaninbackend.dto.UpdateProfileRequest;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.security.AppUserDetails;
import org.mns.clubcaninbackend.security.CanWriteOwnProfile;
import org.mns.clubcaninbackend.security.IsActiveMember;
import org.mns.clubcaninbackend.view.AppUserView;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Lettura e modifica self-service del <b>proprio</b> profilo. L'identita del chiamante viene sempre
 * dal JWT (mai da un id nel path/body): ciascuno vede e aggiorna solo se stesso.
 * <p>
 * Due superfici, di proposito:
 * <ul>
 *   <li><b>{@code /profile/me}</b> — <i>role-agnostic</i>: qualunque {@code AppUser} (membre, coach,
 *       admin) legge e scrive il proprio profilo, e la lettura espone il {@code role} derivato
 *       (contratto per il frontend). La scrittura e gateata {@code @CanWriteOwnProfile}: passano coach
 *       e admin (nessuno statut de suspension), non un membre suspendu.</li>
 *   <li><b>{@code /member/me}</b> — <i>membre-only</i>: preesistente, invariato. Un account non-Member
 *       (Coach/Admin) non possiede un «profilo membre» → 403 da {@code currentMember}. Non si riusa per
 *       il coach (romperebbe l'invariante {@code get/put_me_as_coach_is_forbidden}); la generalizzazione
 *       <b>aggiunge</b> {@code /profile/me} e lascia intatto {@code /member/me}.</li>
 * </ul>
 * La copia dei campi comuni vive in un solo helper ({@link #applyCommonFields}), condiviso dalle due
 * superfici per non duplicarla.
 */
@RestController
@CrossOrigin
public class ProfileController {

    private final AppUserDao appUserDao;
    private final MemberDao memberDao;
    private final PasswordEncoder passwordEncoder;

    public ProfileController(AppUserDao appUserDao, MemberDao memberDao, PasswordEncoder passwordEncoder) {
        this.appUserDao = appUserDao;
        this.memberDao = memberDao;
        this.passwordEncoder = passwordEncoder;
    }

    /** Copia i soli campi comuni modificabili. Unico punto: {@code /profile/me} e {@code /member/me}. */
    private void applyCommonFields(AppUser user, UpdateProfileRequest request) {
        // Si copiano SOLO i campi del DTO: email/isAdmin/stato/registrationDate/id/password non sono nel
        // DTO -> intoccabili per costruzione (nessun rischio di tamper, password preservata).
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setPhoneNumber(request.phoneNumber());
        user.setPhoto(request.photo());
    }

    // ==== /profile/me — role-agnostic (qualunque AppUser) ====

    @GetMapping("/profile/me")
    public ProfileResponse getProfile(@AuthenticationPrincipal AppUserDetails principal) {
        return ProfileResponse.of(principal.getAppUser(), principal.getRole());
    }

    // Coach e admin scrivono sempre il proprio profilo; un membre suspendu no: gate @CanWriteOwnProfile.
    @PutMapping("/profile/me")
    @CanWriteOwnProfile
    public ResponseEntity<Void> updateProfile(@RequestBody @Valid UpdateProfileRequest request,
                                              @AuthenticationPrincipal AppUserDetails principal) {
        AppUser user = principal.getAppUser();
        applyCommonFields(user, request);
        appUserDao.save(user);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    /**
     * Cambio password generalizzato. Stessa logica di {@code /member/me/password}: {@code currentPassword}
     * obbligatoria (rivalidazione che chiude la falla del token rubato), {@code matches} o 403 senza
     * rivelare quale campo. <b>Nessun gate di stato</b> — dottrina «risorse del club» del 14: la password
     * e credenziale dell'utente, la scrive anche un membre sospeso o un coach inattivo.
     */
    @PostMapping("/profile/me/password")
    public ResponseEntity<Void> changeProfilePassword(@RequestBody @Valid ChangePasswordRequest request,
                                                      @AuthenticationPrincipal AppUserDetails principal) {
        AppUser user = principal.getAppUser();

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        user.setPassword(passwordEncoder.encode(request.newPassword()));
        appUserDao.save(user);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    // ==== /member/me — membre-only, invariato (403 coach/admin, gate @IsActiveMember sul sospeso) ====

    /** Il Member autenticato. Un account non-Member (Coach/Admin) non ha profilo membre: 403. */
    private Member currentMember(AppUserDetails principal) {
        AppUser appUser = principal.getAppUser();
        if (!(appUser instanceof Member member)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return member;
    }

    @GetMapping("/member/me")
    @JsonView(AppUserView.class)
    public Member getMyProfile(@AuthenticationPrincipal AppUserDetails principal) {
        return currentMember(principal);
    }

    // Un membre suspendu ne modifie pas son profil : gate @IsActiveMember -> 403.
    @PutMapping("/member/me")
    @IsActiveMember
    public ResponseEntity<Void> updateMyProfile(@RequestBody @Valid UpdateProfileRequest request,
                                                @AuthenticationPrincipal AppUserDetails principal) {
        Member member = currentMember(principal);
        applyCommonFields(member, request);
        memberDao.save(member);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    /**
     * Cambio password self-service del membre. Scorporato da {@code PUT /member/me} di proposito: la
     * {@code currentPassword} e la rivalidazione che impedisce a chi possiede il solo token (JWT
     * rubato) di cambiare la password senza conoscere quella corrente, escludendo il proprietario.
     * Se la corrente non combacia -> 403 <b>senza</b> rivelare quale campo e errato.
     * <p>
     * <b>Nessun gate {@code @IsActiveMember}</b> — a differenza di {@code PUT /member/me}. La regola di
     * 12 non e «un sospeso non scrive» ma «un sospeso non scrive <b>risorse del club</b>»: le tre
     * superfici gateate (cani, prenotazioni via {@code cancel}, profilo) sono tutte risorse del club.
     * La password e credenziale <b>dell'utente</b>, categoria diversa — la categoria e la regola, non un
     * buco nella regola. L'argomento decisivo: una sospensione puo essere la <b>conseguenza</b> di un
     * account compromesso (un admin nota attivita anomala e sospende); col gate, la sanzione
     * toglierebbe al legittimo proprietario l'unica azione che rimedia, peggiorando il problema che
     * l'ha causata. Il gate non aggiungeva protezione, toglieva un rimedio: la sicurezza resta piena
     * senza (autenticazione + {@code currentPassword} obbligatoria + {@code matches}). L'asimmetria lo
     * conferma: un BANNED non arriva mai qui ({@code isEnabled=false} lo respinge al login), quindi la
     * deroga vale solo per chi il sistema autentica ancora — cioe per chi ha ancora un account da
     * proteggere. Un account non-Member (Coach/Admin) non ha profilo membre -> 403 da {@code currentMember};
     * il cambio password generalizzato per gli altri ruoli vive su {@code /profile/me/password}.
     * <p>
     * Limite noto: i JWT sono stateless e non revocabili, quindi un token gia emesso resta valido
     * fino alla scadenza anche dopo il cambio password (nessuna invalidazione lato server).
     */
    @PostMapping("/member/me/password")
    public ResponseEntity<Void> changeMyPassword(@RequestBody @Valid ChangePasswordRequest request,
                                                 @AuthenticationPrincipal AppUserDetails principal) {
        Member member = currentMember(principal);

        if (!passwordEncoder.matches(request.currentPassword(), member.getPassword())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        member.setPassword(passwordEncoder.encode(request.newPassword()));
        memberDao.save(member);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
