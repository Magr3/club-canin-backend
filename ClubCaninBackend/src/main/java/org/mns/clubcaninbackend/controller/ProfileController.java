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
 * Profilo dell'utente loggato (l'id viene sempre dal JWT).
 * /profile/me: per tutti i ruoli, la lettura restituisce anche il ruolo. Un socio sospeso non può modificarlo.
 * /member/me: solo per i soci (403 per coach e admin).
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

    /** Copia i campi modificabili, usato da /profile/me e /member/me. */
    private void applyCommonFields(AppUser user, UpdateProfileRequest request) {
        // Copio solo i campi del DTO: email, ruolo, stato e password non si possono toccare da qui.
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setPhoneNumber(request.phoneNumber());
        user.setPhoto(request.photo());
    }

    // --- /profile/me (tutti i ruoli) ---

    @GetMapping("/profile/me")
    public ProfileResponse getProfile(@AuthenticationPrincipal AppUserDetails principal) {
        return ProfileResponse.of(principal.getAppUser(), principal.getRole());
    }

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
     * Cambio password per tutti i ruoli. Serve la password attuale (se qualcuno ruba il token non basta);
     * se è sbagliata -> 403 senza dire quale campo. Anche un utente sospeso può cambiarla.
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

    // --- /member/me (solo soci) ---

    /** Socio loggato. Coach e admin -> 403. */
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

    // Un socio sospeso non può modificare il profilo.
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
     * Cambio password del socio. Serve la password attuale: con un token rubato non si può cambiare.
     * Se non corrisponde -> 403 senza dire quale campo è sbagliato.
     * Non c'è @IsActiveMember di proposito: un account sospeso magari è stato compromesso,
     * e il proprietario deve comunque poter cambiare la password. Un utente BANNED non arriva qui (non può fare login).
     * Limite: il JWT non si può revocare, un token già emesso resta valido fino alla scadenza.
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
