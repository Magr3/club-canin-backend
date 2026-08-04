package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dto.MemberUpdateResult;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.service.EmailAlreadyUsedException;
import org.mns.clubcaninbackend.service.MemberSuspensionService;
import org.mns.clubcaninbackend.view.AppUserView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
@IsAdmin
public class MemberController {

    protected MemberDao memberDao;
    protected AppUserDao appUserDao;
    protected PasswordEncoder passwordEncoder;
    protected MemberSuspensionService memberSuspensionService;

    @Autowired
    public MemberController(MemberDao memberDao, AppUserDao appUserDao,
                           PasswordEncoder passwordEncoder,
                           MemberSuspensionService memberSuspensionService) {
        this.memberDao = memberDao;
        this.appUserDao = appUserDao;
        this.passwordEncoder = passwordEncoder;
        this.memberSuspensionService = memberSuspensionService;
    }

    @GetMapping("/member/list")
    @JsonView(AppUserView.class)
    public List<Member> getAllMembers() {
        return memberDao.findAll();
    }

    @GetMapping("/member/{id}")
    @JsonView(AppUserView.Detail.class)
    public ResponseEntity<Member> getMember(@PathVariable int id) {
        Optional<Member> optionalMember = memberDao.findById(id);

        if (optionalMember.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        return new ResponseEntity<>(optionalMember.get(), HttpStatus.OK);
    }

    @PostMapping("/member")
    @JsonView(AppUserView.Detail.class)
    public ResponseEntity<Member> createMember(@RequestBody @Validated(AppUser.OnCreate.class) Member memberToInsert) {
        memberToInsert.setId(null);
        // Unicita' dell'email: verificata QUI, come fa gia' POST /api/auth/register (AuthController).
        // Senza, la violazione dell'indice UNIQUE su app_user.email risaliva come DataIntegrityViolation
        // che il DataIntegrityExceptionHandler rilancia deliberatamente per le violazioni NON-FK -> 500,
        // mentre il formulaire admin ha da sempre un ramo 409 «email deja utilisee» che restava codice
        // morto. Il controllo e' su AppUserDao, non sul DAO del sottotipo: l'email e' unica su TUTTI gli
        // AppUser (socio, coach, admin), non per tipo.
        // Il 409 porta il suo {message} (ApiError), non e nudo (ticket 50): «uno status HTTP e una
        // categoria, non una causa» — e un 409 senza corpo obbliga il frontend a indovinare quale. Il
        // testo dice «un autre compte» e non «un autre adherent» perche il controllo qui sopra e su
        // TUTTI gli AppUser: la collisione puo' venire da un coach o da un admin, e mandare l'utilisateur
        // a cercarla fra i soci lo manda a cercare dove non e'.
        if (appUserDao.existsByEmail(memberToInsert.getEmail())) {
            throw new EmailAlreadyUsedException(
                    "Cette adresse email est déjà utilisée par un autre compte.");
        }
        memberToInsert.setIsAdmin(false);
        // memberStatus e' server-owned come isAdmin: la create nasce sempre ACTIVE, mai dallo stato del body
        // (un client fuori dal form non deve poter creare un socio gia' SUSPENDED/BANNED). La sanzione e'
        // esclusiva del PUT /member/{id} (metier MemberSuspensionService), unico punto di transizione. Era
        // @NotNull(OnCreate) e il payload reale del FE (37d) lo omette -> 400: forzarlo qui (e togliere
        // OnCreate dal @NotNull) rende accettato il body che il frontend invia davvero.
        // registrationDate (anch'essa server-owned) NON si forza piu' qui: la garantisce il @PrePersist su
        // AppUser, in un punto solo per member/coach/user/register (41b, censimento 42).
        memberToInsert.setMemberStatus(MemberStatus.ACTIVE);
        memberToInsert.setPassword(passwordEncoder.encode(memberToInsert.getPassword()));
        memberDao.save(memberToInsert);
        return new ResponseEntity<>(memberToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/member/{id}")
    public ResponseEntity<Void> deleteMember(@PathVariable int id) {
        Optional<Member> optionalMember = memberDao.findById(id);

        if (optionalMember.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        memberDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/member/{id}")
    public ResponseEntity<MemberUpdateResult> updateMember(@PathVariable int id, @RequestBody @Validated(AppUser.OnUpdate.class) Member memberToUpdate) {
        Optional<Member> optionalMember = memberDao.findById(id);

        if (optionalMember.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        // previousStatus dal record DB prima di sovrascrivere: la cascata scatta sulla transizione
        // (ACTIVE -> sanzione), non sullo stato finale.
        MemberStatus previousStatus = optionalMember.get().getMemberStatus();

        memberToUpdate.setId(id);
        memberToUpdate.setEmail(optionalMember.get().getEmail());
        memberToUpdate.setPassword(optionalMember.get().getPassword());
        memberToUpdate.setRegistrationDate(optionalMember.get().getRegistrationDate());
        memberToUpdate.setIsAdmin(optionalMember.get().getIsAdmin());

        // Unico punto di transizione di memberStatus: la persistenza e la cascata di annullamento
        // alla sospensione/bannissement vivono nel metier (stessa transazione), mai inline qui. Il
        // conteggio delle prenotazioni annullate esce nel body 200 (0 se la cascata non scatta), cosi
        // l'admin vede quanti posti ha liberato.
        int cancelledReservations =
                memberSuspensionService.applyStatusTransition(memberToUpdate, previousStatus);
        MemberUpdateResult result =
                new MemberUpdateResult(id, memberToUpdate.getMemberStatus(), cancelledReservations);
        return new ResponseEntity<>(result, HttpStatus.OK);
    }
}
