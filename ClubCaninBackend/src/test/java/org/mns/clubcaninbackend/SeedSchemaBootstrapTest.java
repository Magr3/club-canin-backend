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
 * Guardia anti-deriva <b>seed ↔ schema</b> (bug 39). A differenza di tutti gli altri test — che girano su
 * <b>H2 con {@code spring.sql.init.mode=never}</b> e quindi <b>non caricano {@code data.sql}</b> — questa
 * avvia il contesto reale (schema {@code create-drop} dalle entità + seed {@code data.sql}) contro un
 * <b>Postgres usa-e-getta</b> via Testcontainers. È l'unico punto in cui lo schema reale incontra il seed reale.
 *
 * <p>Il solo avvio del contesto coglie i {@code NOT NULL} mancanti nel seed (il difetto 39: {@code coach.status}
 * aggiunto dal 16 e mai seedato → il boot falliva). In più i <b>conteggi per tabella</b> fanno rosso se una riga
 * del seed viene persa o duplicata, non solo se manca una colonna.
 *
 * <p>Nessun {@code @ActiveProfiles("test")}: userebbe H2 e {@code init.mode=never}, cioè il buco stesso. Qui vale
 * il profilo di default ({@code ddl-auto=create-drop}, {@code sql.init.mode=always}, {@code defer=true}), con la
 * connessione dirottata sul container da {@code @ServiceConnection}.
 *
 * <p><b>Richiede Docker.</b> {@code disabledWithoutDocker = true} rende la dipendenza <b>dichiarata</b>: senza un
 * daemon la classe viene <b>saltata</b> (skipped) e la build resta verde, invece di fallire con
 * {@code IllegalStateException: Could not find a valid Docker environment} — una suite rossa per assenza di Docker
 * sembra un difetto del codice e non lo è. Il rovescio va letto: <b>quando è saltata, il seed non è verificato su
 * quella macchina</b>, e nessun altro test lo verifica (gli altri girano su H2 con {@code sql.init.mode=never}).
 * Per questo il nome del test dice cosa si perde saltandolo, e il conteggio «Skipped: 1» va guardato.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class SeedSchemaBootstrapTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    JdbcTemplate jdbc;

    /**
     * Conteggi attesi per tabella (censimento del seed, 31 lug 2026). Aggiornali <b>deliberatamente</b> quando
     * cambi {@code data.sql}: è il punto — la divergenza silenziosa diventa un rosso, non un falso verde.
     */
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
     * Il seed deve popolare la <b>settimana corrente</b>. Senza questo, il riquadro « Cette semaine » del
     * tableau de bord coach apre su <b>0 / 0 / 0 %</b>: il calcolo è corretto (lun→dim, {@code weekBounds}
     * in {@code coach/dashboard.ts}) ma non ha nulla da contare, perché tutte le séance stavano a +60/+70
     * giorni. È la prima schermata dopo il login coach — un difetto di jeu d'essai, non di codice, che però
     * si vede come se fosse di codice.
     *
     * <p>Le bornes sono ricalcolate <b>qui in Java</b> (lunedì→domenica ISO, come il frontend) invece di
     * riusare la {@code date_trunc('week', ...)} del seed: un'asserzione che riusasse la stessa espressione
     * del codice sotto test sarebbe una tautologia.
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
     * Il gesto-vetrina dell'area coach — <i>valider une compétence</i> — ha bisogno di un bersaglio: una
     * séance <b>OPEN</b>, <b>non passata</b>, <b>nella settimana corrente</b> e con almeno un cane
     * <b>CONFIRMED</b>. Senza, la scheda séance della demo è vuota e non c'è nulla da validare.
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
