package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.AcquiredSkillDao;
import org.mns.clubcaninbackend.dao.CourseConfirmedCount;
import org.mns.clubcaninbackend.dao.CourseDao;
import org.mns.clubcaninbackend.dao.ReservationDao;
import org.mns.clubcaninbackend.dto.AdminCourseItem;
import org.mns.clubcaninbackend.dto.CatalogueItem;
import org.mns.clubcaninbackend.dto.CoachCourseItem;
import org.mns.clubcaninbackend.dto.CourseUpdateResult;
import org.mns.clubcaninbackend.dto.SeanceParticipantsView;
import org.mns.clubcaninbackend.model.AcquiredSkill;
import org.mns.clubcaninbackend.model.AppUser;
import org.mns.clubcaninbackend.model.Coach;
import org.mns.clubcaninbackend.model.Course;
import org.mns.clubcaninbackend.model.CourseStatus;
import org.mns.clubcaninbackend.model.Reservation;
import org.mns.clubcaninbackend.model.ReservationStatus;
import org.mns.clubcaninbackend.security.AppUserDetails;
import org.mns.clubcaninbackend.security.IsAdmin;
import org.mns.clubcaninbackend.service.CoachLifecycleService;
import org.mns.clubcaninbackend.service.CourseCancellationService;
import org.mns.clubcaninbackend.service.CourseCapacityException;
import org.mns.clubcaninbackend.view.CourseView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@CrossOrigin
public class CourseController {

    protected CourseDao courseDao;
    protected ReservationDao reservationDao;
    protected AcquiredSkillDao acquiredSkillDao;
    protected CoachLifecycleService coachLifecycleService;
    protected CourseCancellationService courseCancellationService;

    @Autowired
    public CourseController(CourseDao courseDao, ReservationDao reservationDao,
                            AcquiredSkillDao acquiredSkillDao,
                            CoachLifecycleService coachLifecycleService,
                            CourseCancellationService courseCancellationService) {
        this.courseDao = courseDao;
        this.reservationDao = reservationDao;
        this.acquiredSkillDao = acquiredSkillDao;
        this.coachLifecycleService = coachLifecycleService;
        this.courseCancellationService = courseCancellationService;
    }

    /** L'id del coach di destinazione dal corpo della richiesta, o null se assente. */
    private static Integer coachIdOf(Course course) {
        Coach coach = course.getCoach();
        return coach == null ? null : coach.getId();
    }

    /**
     * Il numero di prenotazioni CONFIRMED per corso, da UNA query aggregata (no N+1): base
     * dell'occupazione condivisa da catalogo ({@code freePlaces}) e planning ({@code confirmedCount}).
     * I corsi senza CONFIRMED non compaiono nella mappa (default 0 lato chiamante).
     */
    private Map<Integer, Long> confirmedCountByCourse() {
        return reservationDao.countConfirmedByCourse().stream()
                .collect(Collectors.toMap(
                        CourseConfirmedCount::getCourseId, CourseConfirmedCount::getConfirmedCount));
    }

    /**
     * Il Coach autenticato. Un account non-Coach (Member/admin) non ha un planning da coach: 403.
     * Simmetrico a {@code currentMember} lato prenotazioni (che fa 403 sui non-Membre).
     */
    private Coach currentCoach(AppUserDetails principal) {
        AppUser appUser = principal.getAppUser();
        if (!(appUser instanceof Coach coach)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return coach;
    }

    /**
     * Il planning del coach autenticato (caso d'uso C2, «consulter son planning»): le sole seance
     * che anima ({@code course.coach == chiamante}), scoped dal token (anti-IDOR) e ordinate per
     * data/ora. Projection dedicata {@link CoachCourseItem}: mai l'entita {@code Course} nuda, ne
     * partecipanti/proprietari (RGPD). L'occupazione ({@code confirmedCount}) viene da UNA query
     * aggregata di conteggio (no N+1), come il catalogo, poi mappata per corso.
     */
    @GetMapping("/course/mine")
    public List<CoachCourseItem> getMyPlanning(@AuthenticationPrincipal AppUserDetails principal) {
        Coach coach = currentCoach(principal);

        Map<Integer, Long> confirmedByCourse = confirmedCountByCourse();

        return courseDao.findByCoach(coach.getId()).stream()
                .map(course -> CoachCourseItem.of(
                        course, confirmedByCourse.getOrDefault(course.getId(), 0L)))
                .toList();
    }

    /**
     * I partecipanti di una séance del coach chiamante (casi d'uso C3/C4, scheda séance). È il punto
     * RGPD più pesante del progetto: il coach vede dati personali di <b>terzi</b> (cane +
     * proprietario), esposti come <b>scelta a finalità dichiarata</b> — sicurezza pedagogica in
     * sessione — via una projection dedicata ({@link SeanceParticipantsView}), mai l'entità nuda.
     * Solo il coach <b>titolare</b> ({@code course.coach == chiamante}) legge: un non-Coach o un
     * coach terzo → 403 (anti-IDOR, stesso pattern dei {@code currentMember}); séance inesistente →
     * 404. Compaiono i soli partecipanti <b>CONFIRMED</b> (una CANCELLED ha liberato il posto). Due
     * query aggregate (prenotazioni con cane, competenze dei cani), nessun N+1.
     */
    @GetMapping("/course/{id}/participants")
    public SeanceParticipantsView getParticipants(@PathVariable int id,
                                                  @AuthenticationPrincipal AppUserDetails principal) {
        Coach coach = currentCoach(principal);

        Course course = courseDao.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!Objects.equals(coach.getId(), coachIdOf(course))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        List<Reservation> confirmed = reservationDao.findConfirmedParticipants(id);

        Set<Integer> dogIds = confirmed.stream()
                .map(r -> r.getDog().getId())
                .collect(Collectors.toSet());
        Map<Integer, List<AcquiredSkill>> skillsByDog = dogIds.isEmpty()
                ? Map.of()
                : acquiredSkillDao.findByDogIdIn(dogIds).stream()
                        .collect(Collectors.groupingBy(a -> a.getDog().getId()));

        return SeanceParticipantsView.of(course, confirmed, skillsByDog);
    }

    /**
     * Catalogo pubblico (nessun login): elenco delle sole seance <b>non ancora consumate</b>
     * ({@code date >= oggi}, oggi incluso — {@link CourseDao#findUpcoming}) in forma data-minimized,
     * con {@code freePlaces = maxParticipants - CONFIRMED} calcolato server-side. Le passate sono
     * storia, materia dell'admin ({@code /course/list}), non del socio: il catalogo mostra solo le
     * séance non ancora passate. Il filtro e' sulla <b>data</b>, non sullo stato: una séance futura
     * {@code CANCELLED} compare comunque (sara' {@code BookingPolicy} a rifiutarne la prenotazione),
     * a differenza della direzione «filtro per stato» scartata. Non espone partecipanti ne
     * proprietari (RGPD). I posti liberi vengono da
     * UNA query aggregata di conteggio (no N+1), poi mappata per corso.
     */
    @GetMapping("/course/catalogue")
    public List<CatalogueItem> getCatalogue() {
        Map<Integer, Long> confirmedByCourse = confirmedCountByCourse();

        return courseDao.findUpcoming(LocalDate.now()).stream()
                .map(course -> CatalogueItem.of(
                        course, confirmedByCourse.getOrDefault(course.getId(), 0L)))
                .toList();
    }

    /**
     * Vista di gestione dell'admin (maquette {@code 04}, caso d'uso A9): <b>tutte</b> le seance —
     * passate <b>e</b> future, in ogni stato — con l'occupazione «occupati/max»
     * ({@code confirmedCount}/{@code maxParticipants}). Superficie <b>distinta</b> dal catalogo
     * pubblico ({@code /course/catalogue}, che resta scoping-pubblico-futuro con {@code freePlaces}):
     * l'admin ha bisogno dello storico, il socio no. Projection dedicata {@link AdminCourseItem}, mai
     * l'entita {@code Course} nuda ne partecipanti/proprietari (RGPD). Filtri opzionali: {@code status}
     * (enum reale) e {@code coachId} (serve la sezione «Planning» della fiche coach del 37e — evita un
     * endpoint separato). L'occupazione viene da UNA query aggregata di conteggio (no N+1), come il
     * catalogo, poi mappata per corso.
     */
    @GetMapping("/course/list")
    @IsAdmin
    public List<AdminCourseItem> listCourses(@RequestParam(required = false) CourseStatus status,
                                             @RequestParam(required = false) Integer coachId) {
        Map<Integer, Long> confirmedByCourse = confirmedCountByCourse();

        return courseDao.findForAdmin(status, coachId).stream()
                .map(course -> AdminCourseItem.of(
                        course, confirmedByCourse.getOrDefault(course.getId(), 0L)))
                .toList();
    }

    @PostMapping("/course")
    @IsAdmin
    @JsonView(CourseView.Detail.class)
    public ResponseEntity<Course> createCourse(@RequestBody @Validated(Course.OnCreate.class) Course courseToInsert) {
        courseToInsert.setId(null);
        // minParticipants non e' raccolto dal form (D7, mai applicato): default neutro se assente (colonna NOT NULL).
        if (courseToInsert.getMinParticipants() == null) {
            courseToInsert.setMinParticipants(1);
        }
        // Un coach INACTIVE non e' assegnabile a una nuova seance (422): invariante server-side.
        coachLifecycleService.assertAssignable(coachIdOf(courseToInsert));
        courseDao.save(courseToInsert);
        return new ResponseEntity<>(courseToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/course/{id}")
    @IsAdmin
    public ResponseEntity<Void> deleteCourse(@PathVariable int id) {
        Optional<Course> optionalCourse = courseDao.findById(id);

        if (optionalCourse.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        courseDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/course/{id}")
    @IsAdmin
    public ResponseEntity<CourseUpdateResult> updateCourse(@PathVariable int id, @RequestBody @Validated(Course.OnUpdate.class) Course courseToUpdate) {
        Optional<Course> optionalCourse = courseDao.findById(id);

        if (optionalCourse.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        // Capienza: maxParticipants non puo' scendere sotto le prenotazioni gia' CONFIRMED. Senza questa
        // guardia l'admin poteva portare una seance piena da 8 a 3 e produrre un'occupazione impossibile
        // («6/3» nella lista) e freePlaces NEGATIVO nel catalogo pubblico (CatalogueItem: max - confirmed,
        // senza clamp). Si difende l'invariante in scrittura: clampare in lettura avrebbe solo nascosto
        // il dato incoerente. Nessuna prenotazione confermata viene mai espulsa per far posto.
        long confirmed = reservationDao.countByCourseAndStatus(id, ReservationStatus.CONFIRMED);
        if (courseToUpdate.getMaxParticipants() != null && courseToUpdate.getMaxParticipants() < confirmed) {
            throw new CourseCapacityException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Impossible de réduire la capacité à %d : la séance compte déjà %d inscription(s) confirmée(s)."
                            .formatted(courseToUpdate.getMaxParticipants(), confirmed));
        }

        // Guardia solo se il coach cambia davvero: un coach INACTIVE non e' assegnabile (422). Non si
        // blocca l'editing di un corso storico che conserva il suo coach (poi divenuto INACTIVE).
        Integer newCoachId = coachIdOf(courseToUpdate);
        if (!Objects.equals(newCoachId, coachIdOf(optionalCourse.get()))) {
            coachLifecycleService.assertAssignable(newCoachId);
        }

        // Stato e data dal record DB prima di sovrascrivere: la cascata scatta sulla transizione (->
        // CANCELLED da uno stato diverso), non sullo stato finale; la data persistita e autorevole per
        // il «gia passata» (il body potrebbe portare una data spostata in avanti).
        CourseStatus previousStatus = optionalCourse.get().getCourseStatus();
        LocalDate persistedDate = optionalCourse.get().getDate();

        courseToUpdate.setId(id);
        // courseType è immutabile: per cambiare tipo si ricrea il corso
        courseToUpdate.setCourseType(optionalCourse.get().getCourseType());
        // minParticipants non è modificabile (D7): preservato dal record come courseType, ignorato dal body.
        courseToUpdate.setMinParticipants(optionalCourse.get().getMinParticipants());

        // Unico punto di transizione di courseStatus: persistenza e cascata di annullamento delle
        // prenotazioni CONFIRMED vivono nel metier (stessa transazione), mai inline qui. Il conteggio
        // esce nel body 200 (0 se la cascata non scatta), cosi l'admin sa quanti soci ha colpito.
        int cancelledReservations = courseCancellationService.applyStatusTransition(
                courseToUpdate, previousStatus, persistedDate);
        CourseUpdateResult result =
                new CourseUpdateResult(id, courseToUpdate.getCourseStatus(), cancelledReservations);
        return new ResponseEntity<>(result, HttpStatus.OK);
    }
}
