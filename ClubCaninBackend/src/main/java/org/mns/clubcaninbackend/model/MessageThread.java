package org.mns.clubcaninbackend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Conversazione tra due utenti.
 * Salvo sempre l'id più piccolo in userLow e il più grande in userHigh, con un vincolo unique:
 * così per ogni coppia esiste una sola conversazione.
 * Per il "letto" salvo l'id dell'ultimo messaggio letto da ciascuno e non un timestamp:
 * due messaggi possono avere lo stesso istante, l'id invece è sempre crescente.
 * Sono Integer semplici e non una relazione verso Message, per non avere FK incrociate tra le due tabelle.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "message_thread",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_low_id", "user_high_id"}))
public class MessageThread {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    protected Integer id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_low_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_thread_user_low"))
    protected AppUser userLow;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_high_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_thread_user_high"))
    protected AppUser userHigh;

    @Column(name = "low_last_read_message_id")
    protected Integer lowLastReadMessageId;

    @Column(name = "high_last_read_message_id")
    protected Integer highLastReadMessageId;

    @Column(name = "last_message_at")
    protected LocalDateTime lastMessageAt;

    public boolean isParticipant(AppUser user) {
        return sameId(userLow, user) || sameId(userHigh, user);
    }

    public AppUser other(AppUser me) {
        return sameId(userLow, me) ? userHigh : userLow;
    }

    public Integer lastReadMessageIdOf(AppUser me) {
        return sameId(userLow, me) ? lowLastReadMessageId : highLastReadMessageId;
    }

    public void markReadUpTo(AppUser me, Integer messageId) {
        if (sameId(userLow, me)) {
            lowLastReadMessageId = messageId;
        } else {
            highLastReadMessageId = messageId;
        }
    }

    private static boolean sameId(AppUser a, AppUser b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }
}
