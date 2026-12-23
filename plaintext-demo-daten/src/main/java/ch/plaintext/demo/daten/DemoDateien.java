package ch.plaintext.demo.daten;

import ch.plaintext.ablagen.DateiAblage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Sample files for Tools › Files and the sample diagram (Karte 3032). Runs at every start and only adds what is
 * missing; after the nightly reset everything is back. Writes past {@link DemoSchranke}, which keeps the files
 * read-only for visitors.
 *
 * <p>Karte 3130: the two drawio rows are written with SQL, not with drawio's classes. A dependency on the module, provided
 * included, ends up as {@code braucht=} on one exact version in the index, and every drawio patch would need a demo release.
 */
@Component
public class DemoDateien {

    private static final Logger log = LoggerFactory.getLogger(DemoDateien.class);

    /** The only account with the role «files»; the files module keeps its files under files/&lt;user&gt;. */
    static final String DATEIEN_VON = "root";
    static final List<String> DATEIEN = List.of("Welcome.md", "Examples/Meeting notes.md", "Examples/Products.csv",
            "Examples/plaintext-root overview.png");
    /** Project of the made-up samples on the page «Projekt im Raum» (Karte 3108). */
    static final String PROJEKT = "Bike shop";
    static final List<Beispiel> DIAGRAMME = List.of(
            new Beispiel("plaintext-root overview", "Sample diagram: how an application on plaintext-root is built.", null, null),
            new Beispiel("Bike shop overview", "Sample: the shop and everybody around it.", PROJEKT, Stockwerk.KONTEXT),
            new Beispiel("Online shop", "Sample: the parts of the online shop.", PROJEKT, Stockwerk.BAUSTEIN),
            new Beispiel("Workshop", "Sample: the parts of the workshop.", PROJEKT, Stockwerk.BAUSTEIN),
            new Beispiel("Order process", "Sample: an order from receipt to shipping.", PROJEKT, Stockwerk.DETAIL));
    static final String ORDNER = "drawio";
    private static final String QUELLE = "/demo-dateien/";

    record Beispiel(String name, String beschreibung, String projekt, Stockwerk stockwerk) {
    }

    private final DemoAblagenRegister register;
    private final JdbcTemplate jdbc;

    public DemoDateien(DemoAblagenRegister register, JdbcTemplate jdbc) {
        this.register = register;
        this.jdbc = jdbc;
    }

    /** A demo without samples is better than one that does not start: failures only show up in the log. */
    public void fill() {
        try {
            DateiAblage ablage = register.roh();
            int neu = 0;
            for (String datei : DATEIEN) {
                String pfad = "files/" + DATEIEN_VON + "/" + datei;
                if (!ablage.existiert(pfad)) {
                    ablage.schreibe(pfad, lies("files/" + datei), null);
                    neu++;
                }
            }
            for (String mandat : List.of(DemoDatenLoader.MANDAT_DEFAULT, DemoDatenLoader.MANDAT_EXTRA)) {
                einstellung(ablage, mandat);
                for (Beispiel b : DIAGRAMME) {
                    neu += diagramm(ablage, mandat, b);
                }
            }
            log.info("plaintext-demo: {} sample file(s) and diagram(s) written", neu);
        } catch (IOException | RuntimeException e) {
            log.error("plaintext-demo: sample files or diagrams not written", e);
        }
    }

    private int diagramm(DateiAblage ablage, String mandat) throws IOException {
        LocalDateTime jetzt = LocalDateTime.now();
        if (fehlt("SELECT COUNT(*) FROM drawio_einstellung WHERE mandat = ? AND deleted = FALSE", mandat)) {
            jdbc.update("INSERT INTO drawio_einstellung (mandat, deleted, created_date, last_modified_date, ablage_name, ordner) "
                    + "VALUES (?, FALSE, ?, ?, ?, ?)", mandat, jetzt, jetzt, ablage.name(), ORDNER);
        }
        String pfad = ORDNER + "/" + mandat + "/" + DIAGRAMM;
        if (!fehlt("SELECT COUNT(*) FROM drawio_diagramm WHERE pfad = ? AND mandat = ? AND deleted = FALSE", pfad + ".drawio", mandat)) {
            return 0;
        }
        byte[] xml = lies("drawio/" + b.name() + ".drawio");
        ablage.schreibe(pfad + ".drawio", xml, "application/vnd.jgraph.mxfile");
        ablage.schreibe(pfad + ".svg", lies("drawio/" + DIAGRAMM + ".svg"), "image/svg+xml");
        jdbc.update("INSERT INTO drawio_diagramm (mandat, deleted, created_date, last_modified_date, name, beschreibung, ablage_name, "
                        + "pfad, bild_pfad, bild_format, groesse, inhalt_geaendert, fassung, quelle) "
                        + "VALUES (?, FALSE, ?, ?, ?, ?, ?, ?, ?, 'svg', ?, ?, 1, 'DEMO')",
                mandat, jetzt, jetzt, DIAGRAMM, "Sample diagram: how an application on plaintext-root is built.", ablage.name(),
                pfad + ".drawio", pfad + ".svg", (long) xml.length, OffsetDateTime.now());
        return 1;
    }

    private boolean fehlt(String zaehlung, Object... werte) {
        return jdbc.queryForObject(zaehlung, Integer.class, werte) == 0;
    }

    static byte[] lies(String name) throws IOException {
        try (InputStream in = DemoDateien.class.getResourceAsStream(QUELLE + name)) {
            if (in == null) {
                throw new IOException("sample " + name + " missing in the jar");
            }
            return in.readAllBytes();
        }
    }
}
