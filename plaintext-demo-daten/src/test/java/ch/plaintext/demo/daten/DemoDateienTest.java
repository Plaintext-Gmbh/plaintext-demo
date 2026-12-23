package ch.plaintext.demo.daten;

import ch.plaintext.ablagen.DateiAblage;
import ch.plaintext.demo.h2.H2MigrationRewriter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/** Karte 3032: sample files and the sample diagram for both mandates, idempotent. */
class DemoDateienTest {

    /** Karte 3130: against the tables of drawio's own migrations, because the rows are written with SQL. */
    @Test
    void writesSamplesOnceForBothMandates(@TempDir Path tmp) throws Exception {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                "jdbc:h2:mem:dateien;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", ""));
        Resource[] migrationen = new PathMatchingResourcePatternResolver().getResources("classpath*:db/migration/*__drawio_*.sql");
        Arrays.sort(migrationen, Comparator.comparing(Resource::getFilename));
        for (Resource r : migrationen) {
            if (!r.getFilename().contains("__drawio_link")) {   // read links, need root's tables
                jdbc.execute(H2MigrationRewriter.rewrite(r.getContentAsString(StandardCharsets.UTF_8)));
            }
        }
        DemoAblagenRegister register = new DemoAblagenRegister(tmp.toString());
        DemoDateien d = new DemoDateien(register, jdbc);
        d.fill();
        d.fill();

        DateiAblage a = register.ablage(DemoAblagenRegister.NOTIZEN).orElseThrow();
        for (String f : DemoDateien.DATEIEN) {
            assertThat(a.lies("files/root/" + f)).as(f).isNotEmpty();
        }
        assertThat(jdbc.queryForList("SELECT mandat FROM drawio_einstellung WHERE ablage_name = ? AND ordner = 'drawio' ORDER BY id",
                String.class, DemoAblagenRegister.NOTIZEN)).containsExactly("default", "extra");
        List<Map<String, Object>> zeilen = jdbc.queryForList("SELECT * FROM drawio_diagramm ORDER BY id");
        assertThat(zeilen).extracting(z -> z.get("mandat")).containsExactly("default", "extra");
        for (Map<String, Object> z : zeilen) {
            assertThat(z).containsEntry("ablage_name", DemoAblagenRegister.NOTIZEN).containsEntry("bild_format", "svg")
                    .containsEntry("typ", "allgemein").containsEntry("fassung", 1);
            assertThat((String) z.get("pfad")).startsWith("drawio/" + z.get("mandat") + "/").endsWith(".drawio");
            assertThat(a.lies((String) z.get("pfad"))).hasSize(((Long) z.get("groesse")).intValue());
            assertThat(new String(a.lies((String) z.get("bild_pfad")), StandardCharsets.UTF_8)).contains("<svg", "Your module");
        }
    }

    /** Karte 3130: the index turns every scope but test into braucht= on one exact version. */
    @Test
    void drawioIsNoDependencyOfTheModule() throws Exception {
        assertThat(Pattern.compile("<dependency>.*?</dependency>", Pattern.DOTALL).matcher(Files.readString(Path.of("pom.xml")))
                .results().map(java.util.regex.MatchResult::group).filter(x -> x.contains("<artifactId>plaintext-modul-drawio")))
                .isNotEmpty().allMatch(x -> x.contains("<scope>test</scope>"));
    }

    @Test
    void theFilesOwnerHasTheRole() {
        assertThat(DemoDatenLoader.USERS.get(DemoDateien.DATEIEN_VON).roles()).contains("files");
        assertThat(DemoDatenLoader.USERS.get("user").roles()).contains("drawio");
    }
}
