package org.mns.clubcaninbackend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Una <b>conversazione</b> della messaggistica a rubrica: collega <b>due utenti</b> (glossario:
 * {@code MessageThread}), senza alcun legame con corso o prenotazione. I due partecipanti sono
 * memorizzati in <b>ordine canonico per id</b> ({@code userLow.id < userHigh.id}) con un
 * {@code unique(user_low_id, user_high_id)}: cosi una coppia non ordinata ha <b>una sola</b> riga
 * e un secondo messaggio alla stessa persona ricade nello stesso thread (get-or-create).
 *
 * <p>Lo stato di lettura vive qui, non sul messaggio: {@code lowLastReadAt}/{@code highLastReadAt}
 * sono l'ultima apertura del thread da parte del partecipante low/high; {@code lastMessageAt}
 * l'istante dell'ultimo messaggio. {@code hasNew} e' derivato da questi (nessuna colonna).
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

    @Column(name = "low_last_read_at")
    protected LocalDateTime lowLastReadAt;

    @Column(name = "high_last_read_at")
    protected LocalDateTime highLastReadAt;

    @Column(name = "last_message_at")
    protected LocalDateTime lastMessageAt;

    /** Vero se {@code user} e' uno dei due partecipanti (confronto per id, anti-IDOR). */
    public boolean isParticipant(AppUser user) {
        return sameId(userLow, user) || sameId(userHigh, user);
    }

    /** L'altro capo della conversazione rispetto a {@code me}. */
    public AppUser other(AppUser me) {
        return sameId(userLow, me) ? userHigh : userLow;
    }

    /** L'ultima lettura di {@code me} (colonna low/high a seconda della sua posizione). */
    public LocalDateTime lastReadAtOf(AppUser me) {
        return sameId(userLow, me) ? lowLastReadAt : highLastReadAt;
    }

    /** Segna {@code me} come "letto fino a" {@code when} (verbo di dominio: segnare come letto). */
    public void bumpReadAt(AppUser me, LocalDateTime when) {
        if (sameId(userLow, me)) {
            lowLastReadAt = when;
        } else {
            highLastReadAt = when;
        }
    }

    private static boolean sameId(AppUser a, AppUser b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }
}
