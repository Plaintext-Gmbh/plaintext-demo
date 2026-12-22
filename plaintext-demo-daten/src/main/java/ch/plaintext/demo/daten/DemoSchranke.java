package ch.plaintext.demo.daten;

import ch.plaintext.ablagen.AblageEintrag;
import ch.plaintext.ablagen.DateiAblage;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The limits around the demo's only file store (Karte 3032). The demo is public and its passwords are printed on the
 * website, so every write goes through a list of what is allowed - page, REST and MCP alike: notes and diagrams with
 * their own file types only, a size per file and in total, everything else (above all the folder «files» of
 * Tools › Files) read-only. HTML can therefore never get into the store. The sample files are written by
 * {@link DemoDateien} directly, not through this class.
 */
final class DemoSchranke implements DateiAblage {

    /** Top folder -> file types that may be written there; a folder that is missing here is read-only. */
    static final Map<String, Set<String>> SCHREIBBAR = Map.of(
            "notizen", Set.of("md", "notizen-probe"),   // .notizen-probe: button «Check» on the settings page
            "drawio", Set.of("drawio", "svg", "png", "xml"));
    static final int MAX_DATEI = 2 * 1024 * 1024;
    static final long MAX_GESAMT = 50L * 1024 * 1024;
    static final int MAX_EINTRAEGE = 2000;

    static final String NUR_LESEN = "Public demo: files are read-only. / Öffentliche Demo: Dateien sind nur lesbar.";
    static final String TYP = "Public demo: this file type is not allowed. / Öffentliche Demo: Dieser Dateityp ist nicht erlaubt.";
    static final String ZU_GROSS = "Public demo: file larger than 2 MB. / Öffentliche Demo: Datei grösser als 2 MB.";
    static final String VOLL = "Public demo: the storage is full, it is reset every night. / "
            + "Öffentliche Demo: Der Speicher ist voll, er wird jede Nacht zurückgesetzt.";

    private final DateiAblage innen;

    DemoSchranke(DateiAblage innen) {
        this.innen = innen;
    }

    @Override
    public String name() {
        return innen.name();
    }

    // The size check and the write belong together, otherwise parallel uploads slip past the total.
    @Override
    public void schreibe(String pfad, byte[] daten, String inhaltTyp) throws IOException {
        pruefeTyp(pfad);
        if (daten.length > MAX_DATEI) {
            throw new IOException(ZU_GROSS);
        }
        synchronized (DemoSchranke.class) {
            pruefePlatz(daten.length);
            innen.schreibe(pfad, daten, inhaltTyp);
        }
    }

    @Override
    public void legeOrdnerAn(String pfad) throws IOException {
        pruefeOrdner(pfad);
        synchronized (DemoSchranke.class) {
            pruefePlatz(0);
            innen.legeOrdnerAn(pfad);
        }
    }

    @Override
    public void verschiebe(String von, String nach) throws IOException {
        pruefeOrdner(von);
        pruefeOrdner(nach);
        boolean ordner = innen.liste(eltern(von)).stream().anyMatch(e -> e.ordner() && e.pfad().equals(ohneRand(von)));
        // A folder may only stay below its own top folder: its files were checked for that one.
        if (!oben(von).equals(oben(nach))) {
            throw new IOException(NUR_LESEN);
        }
        if (!ordner) {
            pruefeTyp(nach);
        }
        innen.verschiebe(von, nach);
    }

    @Override
    public void loesche(String pfad) throws IOException {
        pruefeOrdner(pfad);
        innen.loesche(pfad);
    }

    @Override
    public void loescheOrdner(String pfad, boolean rekursiv) throws IOException {
        pruefeOrdner(pfad);
        innen.loescheOrdner(pfad, rekursiv);
    }

    @Override
    public byte[] lies(String pfad) throws IOException {
        return innen.lies(pfad);
    }

    @Override
    public boolean existiert(String pfad) throws IOException {
        return innen.existiert(pfad);
    }

    @Override
    public List<AblageEintrag> liste(String ordner) throws IOException {
        return innen.liste(ordner);
    }

    private static void pruefeOrdner(String pfad) throws IOException {
        if (!SCHREIBBAR.containsKey(oben(pfad))) {
            throw new IOException(NUR_LESEN);
        }
    }

    private static void pruefeTyp(String pfad) throws IOException {
        pruefeOrdner(pfad);
        String p = ohneRand(pfad);
        String datei = p.substring(p.lastIndexOf('/') + 1);
        String endung = datei.substring(datei.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!datei.contains(".") || !SCHREIBBAR.get(oben(pfad)).contains(endung)) {
            throw new IOException(TYP);
        }
    }

    /** Overwritten files count twice for a moment; for a limit against filling the disk that is good enough. */
    private void pruefePlatz(long neu) throws IOException {
        long[] stand = {neu, 1};
        zaehle("", stand);
        if (stand[0] > MAX_GESAMT || stand[1] > MAX_EINTRAEGE) {
            throw new IOException(VOLL);
        }
    }

    private void zaehle(String ordner, long[] stand) throws IOException {
        for (AblageEintrag e : innen.liste(ordner)) {
            stand[1]++;
            if (e.ordner()) {
                zaehle(e.pfad(), stand);
            } else {
                stand[0] += Math.max(0, e.groesse());
            }
        }
    }

    private static String oben(String pfad) {
        String p = ohneRand(pfad);
        int i = p.indexOf('/');
        return i < 0 ? "" : p.substring(0, i);
    }

    private static String eltern(String pfad) {
        String p = ohneRand(pfad);
        int i = p.lastIndexOf('/');
        return i < 0 ? "" : p.substring(0, i);
    }

    /** Same trimming as {@code LokaleDateiAblage}, which rejects {@code ..}, {@code .} and empty segments itself. */
    private static String ohneRand(String pfad) {
        return pfad == null ? "" : pfad.strip().replaceAll("^/+", "").replaceAll("/+$", "");
    }
}
