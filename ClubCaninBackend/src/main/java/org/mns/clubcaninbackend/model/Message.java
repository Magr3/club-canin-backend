package org.mns.clubcaninbackend.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    protected Integer id;

    @NotBlank
    @Size(max = 2000)
    @Column(nullable = false, length = 2000)
    protected String content;

    @NotNull
    @Column(name = "is_read", nullable = false)
    protected Boolean isRead;

    @NotNull
    @PastOrPresent
    @Column(name = "sent_at", nullable = false)
    protected LocalDateTime sentAt;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "sender_id", nullable = false)
    protected AppUser sender;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "receiver_id", nullable = false)
    protected AppUser receiver;

}
