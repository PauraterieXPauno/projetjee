package fr.cytech.bde.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Supprime l'ancienne contrainte d'unicité globale sur l'e-mail des membres.
 *
 * <p>Cette contrainte empêchait deux comptes distincts de posséder chacun un
 * membre portant la même adresse e-mail. La nouvelle contrainte compose
 * l'unicité avec le propriétaire. Hibernate ne supprimant pas les anciennes
 * contraintes avec {@code ddl-auto=update}, on nettoie ici la base existante.</p>
 */
@Component
@Order(0)
public class LegacySchemaMigration implements CommandLineRunner {

    private static final String COLONNE_EMAIL = "EMAIL";

    private final JdbcTemplate jdbcTemplate;

    public LegacySchemaMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        List<String> contraintesHeritees = jdbcTemplate.queryForList("""
                select tc.CONSTRAINT_NAME
                from INFORMATION_SCHEMA.TABLE_CONSTRAINTS tc
                join INFORMATION_SCHEMA.INDEX_COLUMNS ic
                  on ic.INDEX_NAME = tc.INDEX_NAME
                 and ic.TABLE_NAME = tc.TABLE_NAME
                where tc.TABLE_NAME = 'MEMBRES_BUREAU'
                  and tc.CONSTRAINT_TYPE = 'UNIQUE'
                group by tc.CONSTRAINT_NAME
                having count(*) = 1 and max(ic.COLUMN_NAME) = ?
                """, String.class, COLONNE_EMAIL);

        contraintesHeritees.forEach(nom ->
                jdbcTemplate.execute("ALTER TABLE membres_bureau DROP CONSTRAINT IF EXISTS \"" + nom + "\""));
    }
}
