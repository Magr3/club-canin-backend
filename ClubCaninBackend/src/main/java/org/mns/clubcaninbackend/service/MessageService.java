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
import org.mns.clubcaninbackend.dto.SentMessageDto;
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
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Messaggistica: rubrica, lista conversazioni, invio e lettura.
 * Le regole di accesso sono in MessagePolicy. Gli admin appaiono sempre come "Club Canin (Administration)".
 */
@Service
public class MessageService {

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

    /**
     * Rubrica di chi chiama:
     * - socio: i coach + l'amministrazione
     * - coach: i suoi allievi + gli altri coach + l'amministrazione
     * - admin: tutti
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

    /** Conversazioni dell'utente, la più recente in cima. A parità di data ordino per id, così l'ordine è stabile. */
    @Transactional(readOnly = true)
    public List<ThreadSummaryDto> listThreads(AppUser me) {
        return threadDao.findByUserLow_IdOrUserHigh_Id(me.getId(), me.getId()).stream()
                .sorted(Comparator.comparing(MessageThread::getLastMessageAt,
                                Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(MessageThread::getId, Comparator.reverseOrder()))
                .map(thread -> toSummary(thread, me))
                .toList();
    }

    /**
     * Primo messaggio verso qualcuno: cerca la conversazione o la crea, e salva il messaggio nella stessa transazione.
     * Se la conversazione è nuova si controllano le regole di evaluateStart, altrimenti basta essere partecipante.
     */
    @Transactional
    public SentMessageDto sendToRecipient(AppUser caller, Integer recipientId, String content) {
        AppUser recipient = appUserDao.findById(recipientId).orElse(null);
        Integer canonicalAdminId = canonicalAdmin().map(AppUser::getId).orElse(null);

        // Senza destinatario valido si va direttamente sul ramo di creazione, dove evaluateStart rifiuta.
        Optional<MessageThread> existing = recipient == null
                ? Optional.empty()
                : threadDao.findByUserLowAndUserHigh(low(caller, recipient), high(caller, recipient));

        MessageThread thread;
        if (existing.isPresent()) {
            thread = existing.get();
            messagePolicy.evaluateAccess(caller, thread)
                    .ifPresent(reason -> { throw new MessageException(reason); });
        } else {
            messagePolicy.evaluateStart(caller, recipient, canonicalAdminId, reachableMemberIds(caller))
                    .ifPresent(reason -> { throw new MessageException(reason); });
            MessageThread fresh = new MessageThread();
            fresh.setUserLow(low(caller, recipient));
            fresh.setUserHigh(high(caller, recipient));
            thread = threadDao.save(fresh);
        }

        Message message = appendMessage(thread, caller, content, LocalDateTime.now());
        return new SentMessageDto(thread.getId(), toMessageDto(message, caller));
    }

    @Transactional
    public ThreadDetailDto getThread(AppUser me, Integer threadId) {
        MessageThread thread = loadThread(threadId);
        messagePolicy.evaluateAccess(me, thread)
                .ifPresent(reason -> { throw new MessageException(reason); });
        List<Message> messages = messageDao.findByThreadOrderByIdAsc(thread);
        lastOf(messages).ifPresent(last -> {
            thread.markReadUpTo(me, last.getId());
            threadDao.save(thread);
        });
        return toDetail(thread, me, messages);
    }

    @Transactional
    public MessageDto postMessage(AppUser me, Integer threadId, String content) {
        MessageThread thread = loadThread(threadId);
        messagePolicy.evaluateAccess(me, thread)
                .ifPresent(reason -> { throw new MessageException(reason); });
        Message message = appendMessage(thread, me, content, LocalDateTime.now());
        return toMessageDto(message, me);
    }

/** Aggiunge il messaggio e aggiorna il thread: chi invia ha "letto" fino al proprio messaggio. */
    private Message appendMessage(MessageThread thread, AppUser sender, String content, LocalDateTime now) {
        Message message = new Message();
        message.setThread(thread);
        message.setSender(sender);
        message.setContent(content);
        message.setSentAt(now);
        message = messageDao.save(message);

        thread.setLastMessageAt(now);
        thread.markReadUpTo(sender, message.getId());
        threadDao.save(thread);
        return message;
    }

    /** Id dei soci a cui un coach può scrivere (i suoi allievi). Per gli altri ruoli non serve. */
    private Set<Integer> reachableMemberIds(AppUser caller) {
        if (UserRole.of(caller) != UserRole.COACH) {
            return Set.of();
        }
        return reservationDao.findDistinctOwnersByCoach(caller.getId()).stream()
                .map(AppUser::getId)
                .collect(Collectors.toSet());
    }

    private AppUser low(AppUser a, AppUser b) {
        return a.getId() < b.getId() ? a : b;
    }

    private AppUser high(AppUser a, AppUser b) {
        return a.getId() < b.getId() ? b : a;
    }

    private MessageThread loadThread(Integer threadId) {
        return threadDao.findById(threadId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation introuvable."));
    }

    private ThreadSummaryDto toSummary(MessageThread thread, AppUser me) {
        Message lastMessage = messageDao.findTopByThreadOrderByIdDesc(thread).orElse(null);
        boolean lastFromMe = lastMessage != null && sameId(lastMessage.getSender(), me);
        return new ThreadSummaryDto(thread.getId(), interlocutor(thread, me),
                thread.getLastMessageAt(), lastFromMe, hasNew(thread, me, lastMessage));
    }

    private ThreadDetailDto toDetail(MessageThread thread, AppUser me, List<Message> messages) {
        List<MessageDto> dtos = messages.stream()
                .map(message -> toMessageDto(message, me))
                .toList();
        return new ThreadDetailDto(thread.getId(), interlocutor(thread, me),
                hasNew(thread, me, lastOf(messages).orElse(null)), dtos);
    }

    private Optional<Message> lastOf(List<Message> messages) {
        return messages.isEmpty() ? Optional.empty() : Optional.of(messages.get(messages.size() - 1));
    }

    private MessageDto toMessageDto(Message message, AppUser me) {
        return new MessageDto(message.getId(), message.getContent(), message.getSentAt(),
                displayName(message.getSender()), sameId(message.getSender(), me));
    }

    private InterlocutorDto interlocutor(MessageThread thread, AppUser me) {
        AppUser other = thread.other(me);
        return new InterlocutorDto(displayName(other), UserRole.of(other).name());
    }

    /** C'è un messaggio nuovo se l'ultimo messaggio ha un id più grande dell'ultimo letto da me. */
    private boolean hasNew(MessageThread thread, AppUser me, Message lastMessage) {
        if (lastMessage == null) {
            return false;
        }
        Integer myLastReadMessageId = thread.lastReadMessageIdOf(me);
        return myLastReadMessageId == null || lastMessage.getId() > myLastReadMessageId;
    }

    private String displayName(AppUser user) {
        return UserRole.of(user) == UserRole.ADMIN
                ? ADMIN_DISPLAY_NAME
                : user.getFirstName() + " " + user.getLastName();
    }

    /** Admin principale, cercato per email (da configurazione). */
    private Optional<AppUser> canonicalAdmin() {
        return appUserDao.findByEmail(canonicalAdminEmail)
                .filter(u -> Boolean.TRUE.equals(u.getIsAdmin()));
    }

    private static boolean sameId(AppUser a, AppUser b) {
        return a != null && b != null && a.getId() != null && a.getId().equals(b.getId());
    }
}
