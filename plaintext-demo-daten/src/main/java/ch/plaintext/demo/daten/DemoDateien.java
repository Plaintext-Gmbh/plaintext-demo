package ch.plaintext.demo.daten;

import ch.plaintext.ablagen.DateiAblage;
import ch.plaintext.drawio.entity.Diagramm;
import ch.plaintext.drawio.entity.DrawioEinstellung;
import ch.plaintext.drawio.export.BildExport;
import ch.plaintext.drawio.repository.DiagrammRepository;
import ch.plaintext.drawio.repository.DrawioEinstellungRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * Sample files for Tools › Files and the sample diagram (Karte 3032). Runs at every start and only adds what is
 * missing; after the nightly reset everything is back. Writes past {@link DemoSchranke}, which keeps the files
 * read-only for visitors.
 */
@Component
public class DemoDateien {

    private static final Logger log = LoggerFactory.getLogger(DemoDateien.class);

    /** The only account with the role «files»; the files module keeps its files under files/&lt;user&gt;. */
    static final String DATEIEN_VON = "root";
    static final List<String> DATEIEN = List.of("Welcome.md", "Examples/Meeting notes.md", "Examples/Products.csv",
            "Examples/plaintext-root overview.png");
    static final String DIAGRAMM = "plaintext-root overview";
    static final String ORDNER = "drawio";
    private static final String QUELLE = "/demo-dateien/";

    private final DemoAblagenRegister register;
    private final DrawioEinstellungRepository einstellungen;
    private final DiagrammRepository diagramme;

    public DemoDateien(DemoAblagenRegister register, DrawioEinstellungRepository einstellungen, DiagrammRepository diagramme) {
        this.register = register;
        this.einstellungen = einstellungen;
        this.diagramme = diagramme;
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
                neu += diagramm(ablage, mandat);
            }
            log.info("plaintext-demo: {} sample file(s) and diagram(s) written", neu);
        } catch (IOException | RuntimeException e) {
            log.error("plaintext-demo: sample files or diagrams not written", e);
        }
    }

    private int diagramm(DateiAblage ablage, String mandat) throws IOException {
        if (einstellungen.findFirstByMandatAndDeletedFalseOrderByIdAsc(mandat).isEmpty()) {
            DrawioEinstellung e = new DrawioEinstellung();
            e.setMandat(mandat);
            e.setAblageName(ablage.name());
            e.setOrdner(ORDNER);
            einstellungen.save(e);
        }
        String pfad = ORDNER + "/" + mandat + "/" + DIAGRAMM;
        if (diagramme.findByPfadAndMandatAndDeletedFalse(pfad + ".drawio", mandat).isPresent()) {
            return 0;
        }
        byte[] xml = lies("drawio/" + DIAGRAMM + ".drawio");
        ablage.schreibe(pfad + ".drawio", xml, "application/vnd.jgraph.mxfile");
        ablage.schreibe(pfad + ".svg", BildExport.exportiere(new String(xml, StandardCharsets.UTF_8), BildExport.Format.SVG),
                "image/svg+xml");
        Diagramm d = new Diagramm();
        d.setMandat(mandat);
        d.setName(DIAGRAMM);
        d.setBeschreibung("Sample diagram: how an application on plaintext-root is built.");
        d.setAblageName(ablage.name());
        d.setPfad(pfad + ".drawio");
        d.setBildPfad(pfad + ".svg");
        d.setBildFormat("svg");
        d.setGroesse((long) xml.length);
        d.setInhaltGeaendert(Instant.now());
        d.setFassung(1);
        d.setQuelle("DEMO");
        diagramme.save(d);
        return 1;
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
