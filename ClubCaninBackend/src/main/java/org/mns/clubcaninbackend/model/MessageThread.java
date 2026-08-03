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
 * <p>Lo stato di lettura vive qui, non sul messaggio: {@code lowLastReadMessageId}/
 * {@code highLastReadMessageId} sono l'<b>ultimo messaggio letto</b> dal partecipante low/high;
 * {@code lastMessageAt} l'istante dell'ultimo messaggio. {@code hasNew} e' derivato da questi
 * (nessuna colonna).
 *
 * <p>Il progresso di lettura e' un <b>id di messaggio, non un istante</b>: un timestamp non puo'
 * esprimerlo, perche' allo <b>stesso istante</b> devono valere due verita' opposte — «letto» per il
 * mittente (che ha letto fino al proprio messaggio) e «non letto» per il destinatario che quel
 * messaggio l'ha appena ricevuto. Con l'orologio a risoluzione finita i due casi sono
 * indistinguibili e un messaggio arrivato nello stesso scatto di una lettura veniva inghiottito;
 * con l'IDENTITY, monotono e unico, la relazione «viene dopo» e' esatta.
 *
 * <p>Le due colonne sono {@code Integer} semplici e <b>non</b> una {@code @ManyToOne} verso
 * {@link Message}: e' un valore di avanzamento, non un'associazione da navigare, e una FK vera
 * renderebbe le due tabelle mutuamente referenziali ({@code message.thread_id} punta gia' qui).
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

    /** Vero se {@code user} e' uno dei due partecipanti (confronto per id, anti-IDOR). */
    public boolean isParticipant(AppUser user) {
        return sameId(userLow, user) || sameId(userHigh, user);
    }

    /** L'altro capo della conversazione rispetto a {@code me}. */
    public AppUser other(AppUser me) {
        return sameId(userLow, me) ? userHigh : userLow;
    }

    /** L'ultimo messaggio letto da {@code me} (colonna low/high a seconda della sua posizione). */
    public Integer lastReadMessageIdOf(AppUser me) {
        return sameId(userLow, me) ? lowLastReadMessageId : highLastReadMessageId;
    }

    /** Segna {@code me} come "letto fino al" messaggio {@code messageId} (verbo di dominio). */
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
