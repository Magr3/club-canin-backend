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

    @NotBlank(groups = {OnCreate.class, OnUpdate.class})
    @Size(min = 2, max = 50, groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "first_name", nullable = false, length = 50)
    protected String firstName;

    @NotBlank(groups = {OnCreate.class, OnUpdate.class})
    @Size(min = 2, max = 50, groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "last_name", nullable = false, length = 50)
    protected String lastName;

    @NotBlank(groups = {OnCreate.class})
    @Email(groups = {OnCreate.class})
    @Size(max = 255, groups = {OnCreate.class})
    @Column(nullable = false, unique = true, length = 255)
    protected String email;

    @Size(max = 20, groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "phone_number", length = 20)
    protected String phoneNumber;

    @NotBlank(groups = {OnCreate.class})
    @Size(min = 8, groups = {OnCreate.class})
    @Column(nullable = false, length = 255)
    protected String password;

    @Size(max = 100, groups = {OnCreate.class, OnUpdate.class})
    @Column(length = 100)
    protected String photo;

    @NotNull(groups = {OnCreate.class})
    @PastOrPresent(groups = {OnCreate.class})
    @Column(name = "registration_date", nullable = false)
    protected LocalDate registrationDate;

    @OneToMany(mappedBy = "user")
    protected List<Dog> dogs = new ArrayList<>();

    @OneToMany(mappedBy = "sender")
    protected List<Message> sentMessages = new ArrayList<>();

    @OneToMany(mappedBy = "receiver")
    protected List<Message> receivedMessages = new ArrayList<>();

}
