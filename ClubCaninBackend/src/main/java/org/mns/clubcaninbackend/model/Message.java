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
 * Un messaggio dentro un {@link MessageThread} (modello a rubrica). Immutabile: niente modifica
 * ne' cancellazione. Il <b>mittente arriva sempre dal JWT</b>, mai dal body (anti-spoofing); il
 * destinatario e' <b>implicito</b> ({@code thread.other(sender)}), percio' non e' un campo.
 * Rispetto alla vecchia entita' scaffoldata sono stati <b>rimossi</b> {@code isRead} (sostituito da
 * {@code lastReadAt} sul thread) e {@code receiver} (derivabile dall'altro partecipante).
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
