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

/**
 * Messaggio di una conversazione. Non si modifica né si cancella.
 * Il mittente viene dal JWT; il destinatario non serve salvarlo, è l'altro partecipante del thread.
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class Message {

    public interface OnCreate {}

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    protected Integer id;

    @NotNull(groups = OnCreate.class)
    @ManyToOne(optional = false)
    @JoinColumn(name = "thread_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_message_thread"))
    protected MessageThread thread;

    @NotNull(groups = OnCreate.class)
    @ManyToOne(optional = false)
    @JoinColumn(name = "sender_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_message_sender"))
    protected AppUser sender;

    @NotBlank(groups = OnCreate.class)
    @Size(max = 2000, groups = OnCreate.class)
    @Column(nullable = false, length = 2000)
    protected String content;

    @NotNull(groups = OnCreate.class)
    @PastOrPresent(groups = OnCreate.class)
    @Column(name = "sent_at", nullable = false)
    protected LocalDateTime sentAt;
}
