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
 * Verifica che la migration Flyway e le entità JPA siano allineate.
 * Avvia il profilo prod (ddl-auto=validate) su un PostgreSQL vuoto con Testcontainers:
 * se V1__baseline_schema.sql e le @Entity non corrispondono, il contesto non parte e il test fallisce.
 * In dev non si vedrebbe, perché create-drop genera lo schema direttamente dalle entità.
 */
@SpringBootTest
@ActiveProfiles("prod")
@Testcontainers(disabledWithoutDocker = true)
class FlywayMigrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    /**
     * Passo le stesse variabili d'ambiente che usa application-prod.properties (DB_URL, DB_USERNAME,
     * DB_PASSWORD, JWT_SECRET), così il test controlla anche la configurazione di prod.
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

    /** Elenco esplicito delle tabelle attese. */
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

    /** data.sql contiene i dati di demo (con password note): in prod non deve mai essere caricato. */
    @Test
    void il_profilo_prod_non_carica_il_jeu_d_essai_RICHIEDE_DOCKER() {
        Integer utenti = jdbc.queryForObject("SELECT count(*) FROM app_user", Integer.class);
        assertThat(utenti).as("righe in app_user sul profilo prod: il seed di demo non deve caricarsi")
                .isZero();
    }
}
