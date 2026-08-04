package org.mns.clubcaninbackend.security;

import jakarta.validation.Valid;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.service.EmailAlreadyUsedException;
import org.mns.clubcaninbackend.model.Member;
import org.mns.clubcaninbackend.model.MemberStatus;
import org.mns.clubcaninbackend.security.dto.AuthResponse;
import org.mns.clubcaninbackend.security.dto.LoginRequest;
import org.mns.clubcaninbackend.security.dto.RegisterRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Registrazione e login. La registrazione crea un proprietario (Member, ruolo USER derivato);
 * la password e sempre salvata hashata (BCrypt). Il login valido restituisce un JWT.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AppUserDao appUserDao;
    private final MemberDao memberDao;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthController(AppUserDao appUserDao, MemberDao memberDao, PasswordEncoder passwordEncoder,
                          AuthenticationManager authenticationManager, JwtService jwtService) {
        this.appUserDao = appUserDao;
        this.memberDao = memberDao;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    public ResponseEntity<Void> register(@RequestBody @Valid RegisterRequest request) {
        // Il 409 porta il suo {message} (ApiError), non e nudo (ticket 50). L'inscription publique e'
        // la superficie dove il messaggio conta di piu': chi si iscrive non ha un admin accanto che
        // sappia interpretare un codice di stato senza testo.
        if (appUserDao.existsByEmail(request.email())) {
            throw new EmailAlreadyUsedException(
                    "Cette adresse email est déjà utilisée par un autre compte.");
        }

        Member member = new Member();
        member.setFirstName(request.firstName());
        member.setLastName(request.lastName());
        member.setEmail(request.email());
        member.setPhoneNumber(request.phoneNumber());
        member.setPassword(passwordEncoder.encode(request.password()));
        member.setRegistrationDate(LocalDate.now());
        member.setIsAdmin(false);
        member.setMemberStatus(MemberStatus.ACTIVE);
        memberDao.save(member);

        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody @Valid LoginRequest request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.password()));
        } catch (AuthenticationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        String token = jwtService.generateToken(request.email());
        return ResponseEntity.ok(new AuthResponse(token));
    }
}
