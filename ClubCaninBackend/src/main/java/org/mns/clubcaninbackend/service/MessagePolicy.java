package org.mns.clubcaninbackend.service;

import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.MessageThread;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;

/**
 * Regole di accesso della messaggistica. Come BookingPolicy non usa il DB, così si testa facilmente.
 * evaluateStart: chi può aprire una conversazione con chi.
 * evaluateAccess: chi può leggere/scrivere in una conversazione esistente (basta esserne partecipante).
 */
@Component
public class MessagePolicy {

    /**
     * Chi può scrivere a chi:
     * - socio -> coach e admin principale (non altri soci)
     * - coach -> i suoi allievi, altri coach, admin
     * - admin -> tutti
     * Se canonicalAdminId è null nessun admin è raggiungibile.
     */
    public Optional<MessageRejectionReason> evaluateStart(AppUser caller, AppUser recipient,
                                                          Integer canonicalAdminId,
                                                          Set<Integer> callerReachableMemberIds) {
        // Destinatario inesistente o se stessi: stesso errore, per non rivelare se l'utente esiste.
        if (recipient == null || sameId(caller, recipient)) {
            return Optional.of(MessageRejectionReason.RECIPIENT_NOT_ALLOWED);
        }
        UserRole callerRole = UserRole.of(caller);
        UserRole recipientRole = UserRole.of(recipient);
        if (callerRole == UserRole.MEMBER) {
            if (recipientRole == UserRole.MEMBER) {
                return Optional.of(MessageRejectionReason.RECIPIENT_NOT_ALLOWED); // socio -> socio vietato
            }
            if (recipientRole == UserRole.ADMIN && !recipient.getId().equals(canonicalAdminId)) {
                return Optional.of(MessageRejectionReason.RECIPIENT_NOT_ALLOWED); // solo l'admin principale
            }
        }
        // Un coach può scrivere ai soci solo se sono suoi allievi.
        if (callerRole == UserRole.COACH && recipientRole == UserRole.MEMBER
                && !callerReachableMemberIds.contains(recipient.getId())) {
            return Optional.of(MessageRejectionReason.RECIPIENT_NOT_ALLOWED);
        }
        return Optional.empty();
    }

    public Optional<MessageRejectionReason> evaluateAccess(AppUser caller, MessageThread thread) {
        return thread.isParticipant(caller)
                ? Optional.empty()
                : Optional.of(MessageRejectionReason.NOT_A_PARTICIPANT);
    }

    private static boolean sameId(AppUser a, AppUser b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }
}
