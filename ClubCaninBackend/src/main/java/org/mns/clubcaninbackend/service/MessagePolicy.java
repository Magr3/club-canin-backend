package org.mns.clubcaninbackend.service;

import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.MessageThread;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;

/**
 * La <b>regola d'accesso</b> della messaggistica a rubrica, come componente metier <b>puro</b>
 * (stile {@link BookingPolicy}: nessun accesso a DB, fatti iniettati, {@code Optional<motivo>}).
 * Confronti d'identita' <b>per id</b>.
 *
 * <p>Due decisioni distinte:
 * <ul>
 *   <li>{@link #evaluateStart} governa <b>l'apertura</b> di una conversazione (matrice destinatari
 *       + canonicita' admin);</li>
 *   <li>{@link #evaluateAccess} governa <b>lettura e invio</b> su un thread esistente (basta essere
 *       partecipante: aperta la conversazione, entrambi i capi leggono e scrivono — non c'e' piu'
 *       il gate «prenotazione attiva» del vecchio modello contestuale).</li>
 * </ul>
 */
@Component
public class MessagePolicy {

    /**
     * Puo' {@code caller} iniziare una conversazione con {@code recipient}? Matrice destinatari:
     * <b>Membre</b> → Coach e Administration <b>canonica</b> (mai un altro Membre, mai il 2° admin);
     * <b>Coach</b> → in apertura <b>solo i propri allievi</b> (<b>B1</b>) + altri coach + Administration;
     * <b>Admin</b> → chiunque. {@code canonicalAdminId} e' l'id dell'admin canonico (puo' essere
     * {@code null} se non configurato/presente: allora ogni admin e' non ammesso — fail-closed).
     * {@code callerReachableMemberIds} e' il 4° fatto (B1): gli id dei membres che il {@code caller}
     * (se coach) puo' contattare — gli <b>stessi</b> allievi della rubrica; il service lo popola solo
     * quando il caller e' coach, altrimenti passa {@code Set.of()} (ignorato per gli altri ruoli).
     */
    public Optional<MessageRejectionReason> evaluateStart(AppUser caller, AppUser recipient,
                                                          Integer canonicalAdminId,
                                                          Set<Integer> callerReachableMemberIds) {
        // Destinatario inesistente o se stesso: rifiuto uniforme (anti-IDOR, non rivela l'esistenza).
        if (recipient == null || sameId(caller, recipient)) {
            return Optional.of(MessageRejectionReason.RECIPIENT_NOT_ALLOWED);
        }
        UserRole callerRole = UserRole.of(caller);
        UserRole recipientRole = UserRole.of(recipient);
        if (callerRole == UserRole.MEMBER) {
            if (recipientRole == UserRole.MEMBER) {
                return Optional.of(MessageRejectionReason.RECIPIENT_NOT_ALLOWED); // mai Membre↔Membre
            }
            if (recipientRole == UserRole.ADMIN && !recipient.getId().equals(canonicalAdminId)) {
                return Optional.of(MessageRejectionReason.RECIPIENT_NOT_ALLOWED); // solo l'admin canonico
            }
            // recipient COACH o ADMIN canonico → ammesso.
        }
        // B1: un coach apre solo verso i propri allievi (coach→coach e coach→admin restano ammessi).
        if (callerRole == UserRole.COACH && recipientRole == UserRole.MEMBER
                && !callerReachableMemberIds.contains(recipient.getId())) {
            return Optional.of(MessageRejectionReason.RECIPIENT_NOT_ALLOWED);
        }
        // caller ADMIN → chiunque; coach → coach/admin/proprio allievo (self gia' escluso sopra).
        return Optional.empty();
    }

    /** {@code caller} e' partecipante del thread? Altrimenti NOT_A_PARTICIPANT (403, anti-IDOR). */
    public Optional<MessageRejectionReason> evaluateAccess(AppUser caller, MessageThread thread) {
        return thread.isParticipant(caller)
                ? Optional.empty()
                : Optional.of(MessageRejectionReason.NOT_A_PARTICIPANT);
    }

    private static boolean sameId(AppUser a, AppUser b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }
}
