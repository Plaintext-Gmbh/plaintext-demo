package ch.plaintext.demo.daten;

import ch.plaintext.ablagen.DateiAblage;
import ch.plaintext.drawio.entity.Diagramm;
import ch.plaintext.drawio.entity.DrawioEinstellung;
import ch.plaintext.drawio.entity.Stockwerk;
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

    private void einstellung(DateiAblage ablage, String mandat) {
        if (einstellungen.findFirstByMandatAndDeletedFalseOrderByIdAsc(mandat).isEmpty()) {
            DrawioEinstellung e = new DrawioEinstellung();
            e.setMandat(mandat);
            e.setAblageName(ablage.name());
            e.setOrdner(ORDNER);
            einstellungen.save(e);
        }
    }

    private int diagramm(DateiAblage ablage, String mandat, Beispiel b) throws IOException {
        String pfad = ORDNER + "/" + mandat + "/" + b.name();
        if (diagramme.findByPfadAndMandatAndDeletedFalse(pfad + ".drawio", mandat).isPresent()) {
            return 0;
        }
        byte[] xml = lies("drawio/" + b.name() + ".drawio");
        ablage.schreibe(pfad + ".drawio", xml, "application/vnd.jgraph.mxfile");
        ablage.schreibe(pfad + ".svg", BildExport.exportiere(new String(xml, StandardCharsets.UTF_8), BildExport.Format.SVG),
                "image/svg+xml");
        Diagramm d = new Diagramm();
        d.setMandat(mandat);
        d.setName(b.name());
        d.setBeschreibung(b.beschreibung());
        d.setProjekt(b.projekt());
        d.setStockwerk(b.stockwerk() == null ? null : b.stockwerk().wert());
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
