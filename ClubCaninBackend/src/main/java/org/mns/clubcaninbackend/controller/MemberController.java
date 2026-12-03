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
        // Controllo l'email qui: senza, il vincolo UNIQUE del DB darebbe un 500.
        // L'email è unica su tutti gli utenti, per questo il messaggio dice "un autre compte" e non "un autre adhérent".
        if (appUserDao.existsByEmail(memberToInsert.getEmail())) {
            throw new EmailAlreadyUsedException(
                    "Cette adresse email est déjà utilisée par un autre compte.");
        }
        memberToInsert.setIsAdmin(false);
        // Un nuovo socio è sempre ACTIVE: lo stato si cambia solo con PUT /member/{id}.
        // registrationDate la mette il @PrePersist di AppUser.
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

        // Serve lo stato precedente: la cascata parte sul passaggio da ACTIVE a sospeso/bannato.
        MemberStatus previousStatus = optionalMember.get().getMemberStatus();

        memberToUpdate.setId(id);
        memberToUpdate.setEmail(optionalMember.get().getEmail());
        memberToUpdate.setPassword(optionalMember.get().getPassword());
        memberToUpdate.setRegistrationDate(optionalMember.get().getRegistrationDate());
        memberToUpdate.setIsAdmin(optionalMember.get().getIsAdmin());

        // Il service salva e, se il socio viene sospeso o bannato, annulla le sue prenotazioni future (stessa transazione).
        // Restituisco quante ne ha annullate.
        int cancelledReservations =
                memberSuspensionService.applyStatusTransition(memberToUpdate, previousStatus);
        MemberUpdateResult result =
                new MemberUpdateResult(id, memberToUpdate.getMemberStatus(), cancelledReservations);
        return new ResponseEntity<>(result, HttpStatus.OK);
    }
}
