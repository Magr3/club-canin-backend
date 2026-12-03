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

    private static Integer coachIdOf(Course course) {
        Coach coach = course.getCoach();
        return coach == null ? null : coach.getId();
    }

    /**
     * Numero di prenotazioni CONFIRMED per corso, con una sola query (niente N+1).
     * I corsi senza prenotazioni non sono nella mappa: il chiamante usa 0.
     */
    private Map<Integer, Long> confirmedCountByCourse() {
        return reservationDao.countConfirmedByCourse().stream()
                .collect(Collectors.toMap(
                        CourseConfirmedCount::getCourseId, CourseConfirmedCount::getConfirmedCount));
    }

    /** Coach loggato. Se l'utente non è un coach -> 403. */
    private Coach currentCoach(AppUserDetails principal) {
        AppUser appUser = principal.getAppUser();
        if (!(appUser instanceof Coach coach)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        return coach;
    }

    /** Planning del coach loggato: solo le sue séance, prese dal token (anti-IDOR), ordinate per data/ora. */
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
     * Partecipanti di una séance, visibili solo al coach della séance (altrimenti 403, 404 se non esiste).
     * Solo le prenotazioni CONFIRMED. Il coach vede dati di altre persone, quindi uso un DTO con il minimo indispensabile (RGPD).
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
     * Catalogo pubblico, senza login: solo le séance di oggi o future, con i posti liberi calcolati dal server.
     * Filtro sulla data e non sullo stato: una séance annullata compare comunque, è BookingPolicy a rifiutare la prenotazione.
     * Nessun dato su partecipanti o proprietari.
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
     * Vista admin: tutte le séance (passate e future, ogni stato) con posti occupati/max.
     * Filtri opzionali status e coachId (coachId serve al planning nella scheda del coach).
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
        // minParticipants non è nel form ma la colonna è NOT NULL: metto un default.
        if (courseToInsert.getMinParticipants() == null) {
            courseToInsert.setMinParticipants(1);
        }
        // Un coach INACTIVE non può avere nuove séance (422).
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

        // maxParticipants non può scendere sotto le prenotazioni già confermate,
        // altrimenti avremmo "6/3" in lista e posti liberi negativi nel catalogo.
        long confirmed = reservationDao.countByCourseAndStatus(id, ReservationStatus.CONFIRMED);
        if (courseToUpdate.getMaxParticipants() != null && courseToUpdate.getMaxParticipants() < confirmed) {
            throw new CourseCapacityException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Impossible de réduire la capacité à %d : la séance compte déjà %d inscription(s) confirmée(s)."
                            .formatted(courseToUpdate.getMaxParticipants(), confirmed));
        }

        // Controllo il coach solo se cambia: una vecchia séance può tenere un coach diventato INACTIVE.
        Integer newCoachId = coachIdOf(courseToUpdate);
        if (!Objects.equals(newCoachId, coachIdOf(optionalCourse.get()))) {
            coachLifecycleService.assertAssignable(newCoachId);
        }

        // Stato e data letti dal DB prima di sovrascrivere: l'annullamento a cascata parte solo sul passaggio a CANCELLED,
        // e per dire se la séance è passata mi fido della data salvata, non di quella del body.
        CourseStatus previousStatus = optionalCourse.get().getCourseStatus();
        LocalDate persistedDate = optionalCourse.get().getDate();

        courseToUpdate.setId(id);
        // Il tipo di corso non si cambia: per cambiarlo si crea un nuovo corso.
        courseToUpdate.setCourseType(optionalCourse.get().getCourseType());
        courseToUpdate.setMinParticipants(optionalCourse.get().getMinParticipants());

        // Il service salva e annulla le prenotazioni nella stessa transazione.
        // Restituisco quante prenotazioni sono state annullate, così l'admin lo sa.
        int cancelledReservations = courseCancellationService.applyStatusTransition(
                courseToUpdate, previousStatus, persistedDate);
        CourseUpdateResult result =
                new CourseUpdateResult(id, courseToUpdate.getCourseStatus(), cancelledReservations);
        return new ResponseEntity<>(result, HttpStatus.OK);
    }
}
