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

    /**
     * Le conversazioni del chiamante (scoping-per-utente), la piu' recente in cima. A parita' di
     * {@code lastMessageAt} — possibile, l'orologio ha risoluzione finita — decide l'id del thread,
     * cosi l'ordine di visualizzazione e' stabile invece che indefinito.
     */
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
     * Invia il <b>primo</b> messaggio verso {@code recipientId} (A2, materializzazione differita):
     * get-or-create della coppia (in ordine canonico per id) <b>+</b> salvataggio del messaggio in
     * <b>un'unica transazione</b> — nessun thread e' mai salvato senza il suo messaggio. Sul ramo di
     * creazione decide la matrice ({@link MessagePolicy#evaluateStart}, con B1); sul ramo esistente
     * basta essere partecipante ({@link MessagePolicy#evaluateAccess}: il chiamante lo e' per
     * costruzione, cosi non si ri-applica la matrice a una conversazione gia' aperta). Un destinatario
     * inesistente ricade sul ramo creazione → {@code evaluateStart(..., null, ...)} → 403 prima di
     * scrivere.
     */
    @Transactional
    public SentMessageDto sendToRecipient(AppUser caller, Integer recipientId, String content) {
        AppUser recipient = appUserDao.findById(recipientId).orElse(null);
        Integer canonicalAdminId = canonicalAdmin().map(AppUser::getId).orElse(null);

        // La coppia canonica esiste solo con un recipient valido; senza, si va dritti al ramo
        // creazione (evaluateStart rifiuta un destinatario null prima di qualsiasi scrittura).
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
            // recipient e' non-null qui: evaluateStart(null) avrebbe gia' lanciato l'eccezione.
            MessageThread fresh = new MessageThread();
            fresh.setUserLow(low(caller, recipient));
            fresh.setUserHigh(high(caller, recipient));
            thread = threadDao.save(fresh);
        }

        Message message = appendMessage(thread, caller, content, LocalDateTime.now());
        return new SentMessageDto(thread.getId(), toMessageDto(message, caller));
    }

    /** Legge una conversazione (solo se partecipante) e la segna come letta per il chiamante. */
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

    /** Invia un messaggio in una conversazione esistente (solo se partecipante). Mittente dal token. */
    @Transactional
    public MessageDto postMessage(AppUser me, Integer threadId, String content) {
        MessageThread thread = loadThread(threadId);
        messagePolicy.evaluateAccess(me, thread)
                .ifPresent(reason -> { throw new MessageException(reason); });
        Message message = appendMessage(thread, me, content, LocalDateTime.now());
        return toMessageDto(message, me);
    }

    // ---- helper ----

    /**
     * Appende un messaggio al thread e ne aggiorna lo stato: {@code lastMessageAt} = ora e progresso
     * di lettura del mittente = <b>il messaggio appena creato</b> (chi invia ha "letto" fino al
     * proprio messaggio). Condiviso tra {@link #sendToRecipient} (primo messaggio) e
     * {@link #postMessage} (successivi). {@code sentAt} resta l'ora dell'orologio: e' il dato
     * mostrato all'utente, non decide piu' ne' l'ordine ne' {@code hasNew}.
     */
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

    /**
     * B1: gli id dei membres che il {@code caller} puo' contattare in apertura — i propri allievi
     * (owner delle prenotazioni non annullate dei suoi corsi, stessa query della rubrica coach). Per
     * gli altri ruoli e' irrilevante → {@code Set.of()} (la matrice non lo consulta).
     */
    private Set<Integer> reachableMemberIds(AppUser caller) {
        if (UserRole.of(caller) != UserRole.COACH) {
            return Set.of();
        }
        return reservationDao.findDistinctOwnersByCoach(caller.getId()).stream()
                .map(AppUser::getId)
                .collect(Collectors.toSet());
    }

    /** Il partecipante «low» della coppia (id minore): ordine canonico per la riga unica. */
    private AppUser low(AppUser a, AppUser b) {
        return a.getId() < b.getId() ? a : b;
    }

    /** Il partecipante «high» della coppia (id maggiore): ordine canonico per la riga unica. */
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

    /** L'ultimo messaggio di una lista gia' ordinata per id crescente. */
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

    /**
     * Vero se l'ultimo messaggio del thread viene <b>dopo</b> quello letto da {@code me} (fatto
     * derivato). Il confronto e' sull'id — monotono e unico — non sugli istanti: chi invia e' segnato
     * letto fino al proprio messaggio, quindi con i timestamp lo stesso valore avrebbe dovuto
     * significare «letto» per il mittente e «non letto» per il destinatario.
     */
    private boolean hasNew(MessageThread thread, AppUser me, Message lastMessage) {
        if (lastMessage == null) {
            return false;
        }
        Integer myLastReadMessageId = thread.lastReadMessageIdOf(me);
        return myLastReadMessageId == null || lastMessage.getId() > myLastReadMessageId;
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
