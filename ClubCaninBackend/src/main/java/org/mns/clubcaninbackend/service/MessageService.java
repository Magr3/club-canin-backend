package org.mns.clubcaninbackend.service;

import org.mns.clubcaninbackend.dao.AppUserDao;
import org.mns.clubcaninbackend.dao.CoachDao;
import org.mns.clubcaninbackend.dao.MemberDao;
import org.mns.clubcaninbackend.dao.MessageDao;
import org.mns.clubcaninbackend.dao.MessageThreadDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.dto.ContactDto;
import org.mns.clubcaninbackend.dto.InterlocutorDto;
import org.mns.clubcaninbackend.dto.MessageDto;
import org.mns.clubcaninbackend.dto.ThreadDetailDto;
import org.mns.clubcaninbackend.dto.ThreadSummaryDto;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Message;
import org.mns.clubcaninbackend.model.MessageThread;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Orchestrazione della messaggistica a rubrica: rubrica ({@code GET /contacts}) filtrata dalla
 * matrice destinatari e da minimisation des donnees (RGPD), lista conversazioni scoping-per-utente,
 * apertura get-or-create su una <b>coppia canonica</b>, invio e segna-letto. La decisione d'accesso
 * e' delegata al componente puro {@link MessagePolicy}; il mittente arriva sempre dal JWT (anti-IDOR).
 * L'identita' degli admin e' <b>mascherata</b> «Club Canin (Administration)» in ogni DTO.
 */
@Service
public class MessageService {

    /** Etichetta unica con cui ogni admin appare in rubrica e come interlocutore/mittente. */
    public static final String ADMIN_DISPLAY_NAME = "Club Canin (Administration)";

    private final MessageThreadDao threadDao;
    private final MessageDao messageDao;
    private final AppUserDao appUserDao;
    private final MemberDao memberDao;
    private final CoachDao coachDao;
    private final ReservationDao reservationDao;
    private final MessagePolicy messagePolicy;
    private final String canonicalAdminEmail;

    public MessageService(MessageThreadDao threadDao, MessageDao messageDao, AppUserDao appUserDao,
                          MemberDao memberDao, CoachDao coachDao, ReservationDao reservationDao,
                          MessagePolicy messagePolicy,
                          @Value("${messaging.canonical-admin-email}") String canonicalAdminEmail) {
        this.threadDao = threadDao;
        this.messageDao = messageDao;
        this.appUserDao = appUserDao;
        this.memberDao = memberDao;
        this.coachDao = coachDao;
        this.reservationDao = reservationDao;
        this.messagePolicy = messagePolicy;
        this.canonicalAdminEmail = canonicalAdminEmail;
    }

    /** Esito dell'apertura: il dettaglio + se il thread e' stato creato ora (201) o gia' esisteva (200). */
    public record OpenResult(ThreadDetailDto detail, boolean created) {}

    /**
     * La rubrica del chiamante, filtrata dalla matrice destinatari <b>+ RGPD</b>:
     * <ul>
     *   <li><b>MEMBER</b>: i coach + una voce «Administration» (mai altri membres);</li>
     *   <li><b>COACH</b>: solo i membres dei propri corsi (minimisation) + altri coach + «Administration»;</li>
     *   <li><b>ADMIN</b>: tutti i membres + tutti i coach (rubrica piena, proporzionata alla funzione).</li>
     * </ul>
     */
    @Transactional(readOnly = true)
    public List<ContactDto> listContacts(AppUser me) {
        List<AppUser> contacts = new ArrayList<>();
        switch (UserRole.of(me)) {
            case MEMBER -> {
                contacts.addAll(coachDao.findByIsAdminFalse());
                canonicalAdmin().ifPresent(contacts::add);
            }
            case COACH -> {
                contacts.addAll(reservationDao.findDistinctOwnersByCoach(me.getId()));
                coachDao.findByIsAdminFalse().stream()
                        .filter(c -> !sameId(c, me))
                        .forEach(contacts::add);
                canonicalAdmin().ifPresent(contacts::add);
            }
            case ADMIN -> {
                contacts.addAll(memberDao.findByIsAdminFalse());
                contacts.addAll(coachDao.findByIsAdminFalse());
            }
        }
        return contacts.stream()
                .filter(u -> !sameId(u, me))
                .map(u -> new ContactDto(u.getId(), displayName(u), UserRole.of(u).name()))
                .toList();
    }

    /** Le conversazioni del chiamante (scoping-per-utente), la piu' recente in cima. */
    @Transactional(readOnly = true)
    public List<ThreadSummaryDto> listThreads(AppUser me) {
        return threadDao.findByUserLow_IdOrUserHigh_Id(me.getId(), me.getId()).stream()
                .sorted(Comparator.comparing(MessageThread::getLastMessageAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(thread -> toSummary(thread, me))
                .toList();
    }

    /**
     * Inizia (get-or-create) una conversazione verso {@code recipientId}, secondo la matrice. La
     * coppia e' memorizzata in ordine canonico per id; l'apertura segna il chiamante come letto.
     */
    @Transactional
    public OpenResult startThread(AppUser caller, Integer recipientId) {
        AppUser recipient = appUserDao.findById(recipientId).orElse(null);
        Integer canonicalAdminId = canonicalAdmin().map(AppUser::getId).orElse(null);
        messagePolicy.evaluateStart(caller, recipient, canonicalAdminId)
                .ifPresent(reason -> { throw new MessageException(reason); });

        boolean callerIsLow = caller.getId() < recipient.getId();
        AppUser low = callerIsLow ? caller : recipient;
        AppUser high = callerIsLow ? recipient : caller;

        Optional<MessageThread> existing = threadDao.findByUserLowAndUserHigh(low, high);
        boolean created = existing.isEmpty();
        MessageThread thread = existing.orElseGet(() -> {
            MessageThread fresh = new MessageThread();
            fresh.setUserLow(low);
            fresh.setUserHigh(high);
            return fresh;
        });
        thread.bumpReadAt(caller, LocalDateTime.now());
        thread = threadDao.save(thread);
        return new OpenResult(toDetail(thread, caller), created);
    }

    /** Legge una conversazione (solo se partecipante) e la segna come letta per il chiamante. */
    @Transactional
    public ThreadDetailDto getThread(AppUser me, Integer threadId) {
        MessageThread thread = loadThread(threadId);
        messagePolicy.evaluateAccess(me, thread)
                .ifPresent(reason -> { throw new MessageException(reason); });
        thread.bumpReadAt(me, LocalDateTime.now());
        threadDao.save(thread);
        return toDetail(thread, me);
    }

    /** Invia un messaggio in una conversazione (solo se partecipante). Mittente dal token. */
    @Transactional
    public MessageDto postMessage(AppUser me, Integer threadId, String content) {
        MessageThread thread = loadThread(threadId);
        messagePolicy.evaluateAccess(me, thread)
                .ifPresent(reason -> { throw new MessageException(reason); });

        LocalDateTime now = LocalDateTime.now();
        Message message = new Message();
        message.setThread(thread);
        message.setSender(me);
        message.setContent(content);
        message.setSentAt(now);
        message = messageDao.save(message);

        thread.setLastMessageAt(now);
        thread.bumpReadAt(me, now); // chi invia ha "letto" fino al proprio messaggio
        threadDao.save(thread);
        return toMessageDto(message, me);
    }

    // ---- helper ----

    private MessageThread loadThread(Integer threadId) {
        return threadDao.findById(threadId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation introuvable."));
    }

    private ThreadSummaryDto toSummary(MessageThread thread, AppUser me) {
        boolean lastFromMe = messageDao.findTopByThreadOrderBySentAtDesc(thread)
                .map(last -> sameId(last.getSender(), me))
                .orElse(false);
        return new ThreadSummaryDto(thread.getId(), interlocutor(thread, me),
                thread.getLastMessageAt(), lastFromMe, hasNew(thread, me));
    }

    private ThreadDetailDto toDetail(MessageThread thread, AppUser me) {
        List<MessageDto> messages = messageDao.findByThreadOrderBySentAtAsc(thread).stream()
                .map(message -> toMessageDto(message, me))
                .toList();
        return new ThreadDetailDto(thread.getId(), interlocutor(thread, me), hasNew(thread, me), messages);
    }

    private MessageDto toMessageDto(Message message, AppUser me) {
        return new MessageDto(message.getId(), message.getContent(), message.getSentAt(),
                displayName(message.getSender()), sameId(message.getSender(), me));
    }

    private InterlocutorDto interlocutor(MessageThread thread, AppUser me) {
        AppUser other = thread.other(me);
        return new InterlocutorDto(displayName(other), UserRole.of(other).name());
    }

    /** Vero se il thread ha un ultimo messaggio non ancora letto da {@code me} (fatto derivato). */
    private boolean hasNew(MessageThread thread, AppUser me) {
        LocalDateTime lastMessageAt = thread.getLastMessageAt();
        if (lastMessageAt == null) {
            return false;
        }
        LocalDateTime myLastReadAt = thread.lastReadAtOf(me);
        return myLastReadAt == null || lastMessageAt.isAfter(myLastReadAt);
    }

    /** Nome visualizzato: mascherato per gli admin, nome reale altrimenti. */
    private String displayName(AppUser user) {
        return UserRole.of(user) == UserRole.ADMIN
                ? ADMIN_DISPLAY_NAME
                : user.getFirstName() + " " + user.getLastName();
    }

    /** L'admin canonico (per email da configurazione), se esiste ed e' effettivamente un admin. */
    private Optional<AppUser> canonicalAdmin() {
        return appUserDao.findByEmail(canonicalAdminEmail)
                .filter(u -> Boolean.TRUE.equals(u.getIsAdmin()));
    }

    private static boolean sameId(AppUser a, AppUser b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }
}
