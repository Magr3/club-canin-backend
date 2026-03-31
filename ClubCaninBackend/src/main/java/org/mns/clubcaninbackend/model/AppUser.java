package org.mns.clubcaninbackend.model;


import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Inheritance (strategy = InheritanceType.JOINED)
public class AppUser {

    public interface OnUpdate {};
    public interface OnCreate {};

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    protected Integer id;

    @NotBlank
    @Size(min = 2, max = 50)
    @Column(name = "first_name", nullable = false, length = 50)
    protected String firstName;

    @NotBlank
    @Size(min = 2, max = 50)
    @Column(name = "last_name", nullable = false, length = 50)
    protected String lastName;

    @NotBlank
    @Email
    @Size(max = 255)
    @Column(nullable = false, unique = true, length = 255)
    protected String email;

    @Size(max = 20)
    @Column(name = "phone_number", length = 20)
    protected String phoneNumber;

    @NotBlank
    @Size(min = 8)
    @Column(nullable = false, length = 255)
    protected String password;

    @Size(max = 100)
    @Column(length = 100)
    protected String photo;

    @NotNull
    @PastOrPresent
    @Column(name = "registration_date", nullable = false)
    protected LocalDate registrationDate;

    @OneToMany(mappedBy = "user")
    protected List<Dog> dogs = new ArrayList<>();

    @OneToMany(mappedBy = "sender")
    protected List<Message> sentMessages = new ArrayList<>();

    @OneToMany(mappedBy = "receiver")
    protected List<Message> receivedMessages = new ArrayList<>();

}
