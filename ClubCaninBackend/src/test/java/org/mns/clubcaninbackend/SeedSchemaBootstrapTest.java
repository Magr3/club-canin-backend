package org.mns.clubcaninbackend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Avvia l'app con PostgreSQL vero (Testcontainers) e carica data.sql.
 * Gli altri test usano H2 senza data.sql, quindi solo qui si vede se il seed è compatibile con lo schema
 * (es. una colonna NOT NULL aggiunta e non riempita nel seed).
 * Niente @ActiveProfiles("test"): userebbe H2 e salterebbe proprio il seed.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class SeedSchemaBootstrapTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    JdbcTemplate jdbc;

    /** Righe attese per tabella: da aggiornare quando si modifica data.sql. */
    private static final Map<String, Integer> EXPECTED_ROWS = new LinkedHashMap<>() {{
        put("app_user", 14);
        put("member", 8);
        put("coach", 4);
        put("breed", 5);
        put("dog", 14);
        put("course_type", 4);
        put("course", 9);
        put("reservation", 13);
        put("skill", 6);
        put("course_type_skill", 3);
        put("acquired_skill", 13);
        put("message_thread", 3);
        put("message", 7);
    }};

    @Test
    void il_contesto_si_avvia_e_il_seed_carica_coi_conteggi_attesi_RICHIEDE_DOCKER() {
        EXPECTED_ROWS.forEach((table, expected) ->
                assertThat(count(table)).as("righe nella tabella '%s'", table).isEqualTo(expected));
    }

    /**
     * Il seed deve avere séance nella settimana corrente, altrimenti la dashboard del coach mostra 0.
     * Calcolo lunedì e domenica in Java invece di riusare date_trunc del seed, per non testare il codice con se stesso.
     */
    @Test
    void il_seed_popola_la_settimana_corrente_del_coach_RICHIEDE_DOCKER() {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        LocalDate sunday = monday.plusDays(6);

        Integer inWeek = jdbc.queryForObject(
                "SELECT count(*) FROM course WHERE date BETWEEN ? AND ?",
                Integer.class, monday, sunday);

        assertThat(inWeek)
                .as("séance nella settimana corrente (%s → %s): sotto 2 il riquadro « Cette semaine » resta a zero",
                        monday, sunday)
                .isGreaterThanOrEqualTo(2);
    }

    /**
     * Ci deve essere una séance OPEN di questa settimana con almeno un cane CONFIRMED,
     * altrimenti nella demo il coach non ha niente da validare.
     */
    @Test
    void la_settimana_corrente_offre_una_seance_con_inscrits_da_validare_RICHIEDE_DOCKER() {
        LocalDate monday = LocalDate.now().with(DayOfWeek.MONDAY);
        LocalDate sunday = monday.plusDays(6);

        Integer seances = jdbc.queryForObject("""
                SELECT count(DISTINCT c.id)
                  FROM course c
                  JOIN reservation r ON r.course_id = c.id AND r.reservation_status = 'CONFIRMED'
                 WHERE c.course_status = 'OPEN'
                   AND c.date >= CURRENT_DATE
                   AND c.date BETWEEN ? AND ?
                """, Integer.class, monday, sunday);

        assertThat(seances)
                .as("séance OPEN non passate con almeno un inscrit nella settimana corrente (%s → %s)",
                        monday, sunday)
                .isGreaterThanOrEqualTo(1);
    }

    private int count(String table) {
        Integer n = jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
        return n == null ? -1 : n;
    }
}
