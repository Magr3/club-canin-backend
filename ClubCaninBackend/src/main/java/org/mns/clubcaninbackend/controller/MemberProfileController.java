package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.validation.Valid;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dto.UpdateProfileRequest;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.security.AppUserDetails;
import org.mns.clubcaninbackend.security.IsActiveMember;
import org.mns.clubcaninbackend.view.AppUserView;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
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

    public MemberProfileController(MemberDao memberDao) {
        this.memberDao = memberDao;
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
}
