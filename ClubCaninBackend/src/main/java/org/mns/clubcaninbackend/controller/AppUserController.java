package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dto.ApiError;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.view.AppUserView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
public class AppUserController {

    protected AppUserDao appUserDao;
    protected PasswordEncoder passwordEncoder;

    /** L'admin principale è il contatto della messaggistica: non si può eliminare. */
    private final String canonicalAdminEmail;

    @Autowired
    public AppUserController(AppUserDao appUserDao, PasswordEncoder passwordEncoder,
                             @Value("${messaging.canonical-admin-email}") String canonicalAdminEmail) {
        this.appUserDao = appUserDao;
        this.passwordEncoder = passwordEncoder;
        this.canonicalAdminEmail = canonicalAdminEmail;
    }

    @GetMapping("/user/list")
    @JsonView(AppUserView.class)
    public List<AppUser> getAllUser() {
        return appUserDao.findAll();
    }

    @GetMapping("/user/{id}")
    @JsonView(AppUserView.Detail.class)
    public ResponseEntity<AppUser> getUser(@PathVariable int id) {
        Optional<AppUser> optionalUser = appUserDao.findById(id);

        if (optionalUser.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        return new ResponseEntity<>(optionalUser.get(), HttpStatus.OK);
    }

    @PostMapping("/user")
    @JsonView(AppUserView.Detail.class)
    public ResponseEntity<AppUser> createUser(@RequestBody @Validated(AppUser.OnCreate.class) AppUser userToInsert) {
        userToInsert.setId(null);
        userToInsert.setIsAdmin(false);
        userToInsert.setPassword(passwordEncoder.encode(userToInsert.getPassword()));
        appUserDao.save(userToInsert);
        return new ResponseEntity<>(userToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/user/{id}")
    public ResponseEntity<?> deleteUser (@PathVariable int id)  {
        Optional<AppUser> optionalUser = appUserDao.findById(id);

        if (optionalUser.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        AppUser target = optionalUser.get();

        // L'admin principale non si può eliminare (è il contatto della messaggistica).
        if (target.getEmail().equalsIgnoreCase(canonicalAdminEmail)) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(
                    "Ce compte est l'administrateur canonique du club : il ne peut pas être supprimé."));
        }

        // Non eliminare l'ultimo admin, altrimenti nessuno può più amministrare.
        if (Boolean.TRUE.equals(target.getIsAdmin()) && appUserDao.countByIsAdminTrue() <= 1) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(
                    "Impossible de supprimer le dernier administrateur du club."));
        }

        appUserDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/user/{id}")
    public ResponseEntity<Void> updateUser(@PathVariable int id, @RequestBody @Validated(AppUser.OnUpdate.class) AppUser userToUpdate) {
        Optional<AppUser> optionalUser = appUserDao.findById(id);

        if (optionalUser.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        userToUpdate.setId(id);

        userToUpdate.setEmail(optionalUser.get().getEmail());
        userToUpdate.setPassword(optionalUser.get().getPassword());
        userToUpdate.setRegistrationDate(optionalUser.get().getRegistrationDate());
        userToUpdate.setIsAdmin(optionalUser.get().getIsAdmin());

        appUserDao.save(userToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);

    }
}

