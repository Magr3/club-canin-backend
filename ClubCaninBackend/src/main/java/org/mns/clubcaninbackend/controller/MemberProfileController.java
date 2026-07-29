package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.validation.Valid;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dto.ChangePasswordRequest;
import org.mns.clubcaninbackend.dto.UpdateProfileRequest;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.security.AppUserDetails;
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
 * Lettura e modifica self-service del <b>proprio</b> profilo (caso d'uso M1). L'identita del
 * chiamante viene sempre dal JWT (mai da un id nel path/body): il Membre puo vedere e aggiornare
 * solo se stesso. Fuori da {@code /api/auth/**} (che e {@code permitAll}) e da {@code MemberController}
 * (che e {@code @IsAdmin}): questi endpoint cadono sotto {@code anyRequest().authenticated()}.
 * Un account non-Member (Coach/Admin) non possiede un «profilo membre»: 403.
 * <p>
 * Il cambio password e l'email restano fuori da questo endpoint: il primo richiede la
 * {@code currentPassword} (endpoint dedicato, ticket separato), la seconda una rivalidazione.
 */
@RestController
@CrossOrigin
public class MemberProfileController {

    private final MemberDao memberDao;
    private final PasswordEncoder passwordEncoder;

    public MemberProfileController(MemberDao memberDao, PasswordEncoder passwordEncoder) {
        this.memberDao = memberDao;
        this.passwordEncoder = passwordEncoder;
    }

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

        // Si copiano SOLO i campi del DTO: email/isAdmin/memberStatus/registrationDate/id/password
        // non sono nel DTO -> intoccabili per costruzione (nessun rischio di tamper, password preservata).
        member.setFirstName(request.firstName());
        member.setLastName(request.lastName());
        member.setPhoneNumber(request.phoneNumber());
        member.setPhoto(request.photo());

        memberDao.save(member);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    /**
     * Cambio password self-service. Scorporato da {@code PUT /member/me} di proposito: la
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
     * proteggere. Un account non-Member (Coach/Admin) non ha profilo membre -> 403 da {@code currentMember}.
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
