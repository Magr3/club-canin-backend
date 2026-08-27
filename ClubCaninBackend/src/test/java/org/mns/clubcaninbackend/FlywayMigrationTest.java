package org.mns.clubcaninbackend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guardia anti-deriva <b>migration ↔ entità</b>, gemella di {@link SeedSchemaBootstrapTest} (che sorveglia
 * invece <i>seed ↔ schema</i>).
 *
 * <p><b>Cosa dimostra.</b> Avvia il profilo <b>{@code prod}</b> — quello vero, non una configurazione da test —
 * contro un Postgres usa-e-getta <b>vuoto</b>. Lì {@code ddl-auto=validate}: Hibernate non crea più nulla, si
 * limita a confrontare le entità con lo schema che trova. Quindi il <b>solo avvio del contesto</b> è
 * l'asserzione principale: se {@code V1__baseline_schema.sql} e le {@code @Entity} divergono anche di una
 * colonna, il contesto <b>non parte</b> e il test è rosso.
 *
 * <p><b>Perché serve.</b> In sviluppo la deriva è invisibile: {@code create-drop} rigenera lo schema
 * <i>dalle entità</i>, quindi aggiungere un campo e dimenticare la migration funziona benissimo in locale e
 * rompe solo il giorno del deploy. Questo test sposta quel fallimento in CI, dove costa qualche secondo
 * invece di una messa in produzione.
 *
 * <p><b>Quando diventa rosso, cosa fare.</b> Non modificare {@code V1__baseline_schema.sql}: Flyway ne
 * verifica il checksum e una migration già applicata è immutabile. Si aggiunge un {@code V2__...sql} che
 * porta lo schema dove le entità lo vogliono.
 *
 * <p><b>Richiede Docker</b>, con la stessa convenzione di {@code SeedSchemaBootstrapTest}: senza daemon la
 * classe è <b>saltata</b> e la build resta verde. Il rovescio va letto — quando è saltata, la corrispondenza
 * migration/entità non è verificata su quella macchina, e nessun altro test la copre.
 */
@SpringBootTest
@ActiveProfiles("prod")
@Testcontainers(disabledWithoutDocker = true)
class FlywayMigrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    /**
     * Alimenta le <b>stesse variabili d'ambiente</b> che {@code application-prod.properties} si aspetta
     * ({@code DB_URL}/{@code DB_USERNAME}/{@code DB_PASSWORD}, piu {@code JWT_SECRET}) invece di scavalcare
     * la configurazione con {@code @ServiceConnection}. Così il test esercita anche il cablaggio del profilo
     * prod: se qualcuno rinomina una di quelle variabili, il test se ne accorge.
     *
     * <p>{@code JWT_SECRET} e qui per la stessa ragione delle altre tre, non per far passare il test: sul
     * profilo {@code prod} il secret di firma e dichiarato <b>senza default</b>, quindi la sua assenza deve
     * impedire l'avvio. Registrarlo qui estende a lui la garanzia gia enunciata sopra — un {@code prod} che
     * si dimenticasse quella riga diventa un rosso, non un avvio silenzioso con il segreto di sviluppo.
     */
    @DynamicPropertySource
    static void connessioneDalContainer(DynamicPropertyRegistry registry) {
        registry.add("DB_URL", postgres::getJdbcUrl);
        registry.add("DB_USERNAME", postgres::getUsername);
        registry.add("DB_PASSWORD", postgres::getPassword);
        registry.add("JWT_SECRET", () -> "test-secret-0123456789-0123456789-0123456789-abcdef");
    }

    @Autowired
    JdbcTemplate jdbc;

    /**
     * Le 13 tabelle del MPD. L'elenco è esplicito di proposito: una migration che ne dimenticasse una
     * passerebbe comunque {@code validate} se anche l'entità corrispondente sparisse, e qui invece no.
     */
    private static final List<String> EXPECTED_TABLES = List.of(
            "acquired_skill", "app_user", "breed", "coach", "course", "course_type", "course_type_skill",
            "dog", "member", "message", "message_thread", "reservation", "skill");

    @Test
    void la_migration_si_applica_e_hibernate_valida_lo_schema_RICHIEDE_DOCKER() {
        Integer applicate = jdbc.queryForObject(
                "SELECT count(*) FROM flyway_schema_history WHERE success = true", Integer.class);
        assertThat(applicate).as("migration applicate con successo").isGreaterThanOrEqualTo(1);

        String baseline = jdbc.queryForObject(
                "SELECT version FROM flyway_schema_history WHERE installed_rank = 1", String.class);
        assertThat(baseline).as("la prima migration applicata").isEqualTo("1");
    }

    @Test
    void la_migration_crea_tutte_le_tabelle_del_mpd_RICHIEDE_DOCKER() {
        List<String> presenti = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public' "
                        + "AND table_type = 'BASE TABLE' AND table_name <> 'flyway_schema_history' "
                        + "ORDER BY table_name",
                String.class);

        assertThat(presenti).as("tabelle create da V1__baseline_schema.sql")
                .containsExactlyElementsOf(EXPECTED_TABLES);
    }

    /**
     * {@code data.sql} è il jeu d'essai della demo, non dati di produzione: sul profilo prod
     * {@code spring.sql.init.mode=never} deve tenerlo fuori. Se un giorno qualcuno lo riattivasse per
     * comodità, il seed — password note e tutto — finirebbe in un database vero.
     */
    @Test
    void il_profilo_prod_non_carica_il_jeu_d_essai_RICHIEDE_DOCKER() {
        Integer utenti = jdbc.queryForObject("SELECT count(*) FROM app_user", Integer.class);
        assertThat(utenti).as("righe in app_user sul profilo prod: il seed di demo non deve caricarsi")
                .isZero();
    }
}
