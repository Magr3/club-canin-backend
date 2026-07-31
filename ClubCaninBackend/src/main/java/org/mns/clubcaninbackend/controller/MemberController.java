package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dto.MemberUpdateResult;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.service.MemberSuspensionService;
import org.mns.clubcaninbackend.view.AppUserView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
@IsAdmin
public class MemberController {

    protected MemberDao memberDao;
    protected PasswordEncoder passwordEncoder;
    protected MemberSuspensionService memberSuspensionService;

    @Autowired
    public MemberController(MemberDao memberDao, PasswordEncoder passwordEncoder,
                           MemberSuspensionService memberSuspensionService) {
        this.memberDao = memberDao;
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
        memberToInsert.setIsAdmin(false);
        // Campi server-owned, forzati come isAdmin (il client non li imposta, non li invia):
        // - memberStatus: la create nasce sempre ACTIVE, mai dallo stato del body (un client fuori dal form
        //   non deve poter creare un socio gia' SUSPENDED/BANNED). La sanzione e' esclusiva del PUT /member/{id}
        //   (metier MemberSuspensionService), unico punto di transizione.
        // - registrationDate: la data d'iscrizione e' "adesso", non un valore dettato dal chiamante.
        // Entrambi erano @NotNull(OnCreate) e il payload reale del FE (37d) li omette -> 400: forzarli qui
        // (e togliere OnCreate dai loro @NotNull) rende accettato il body che il frontend invia davvero.
        memberToInsert.setMemberStatus(MemberStatus.ACTIVE);
        memberToInsert.setRegistrationDate(LocalDate.now());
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
