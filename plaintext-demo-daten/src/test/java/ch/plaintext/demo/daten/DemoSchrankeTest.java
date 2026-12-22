package ch.plaintext.demo.daten;

import ch.plaintext.ablagen.DateiAblage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Karte 3032: what visitors of the public demo can and cannot do with the file store. */
class DemoSchrankeTest {

    private static final byte[] X = "x".getBytes(StandardCharsets.UTF_8);

    @TempDir
    Path tmp;
    private DateiAblage roh;
    private DateiAblage a;

    @BeforeEach
    void setUp() throws IOException {
        DemoAblagenRegister register = new DemoAblagenRegister(tmp.toString());
        roh = register.roh();
        a = register.ablage(DemoAblagenRegister.NOTIZEN).orElseThrow();
        roh.schreibe("files/root/Welcome.md", X, null);
        roh.schreibe("drawio/default/a.drawio", X, null);
    }

    @Test
    void filesAreReadOnlyInEveryWay() throws IOException {
        assertThat(a.lies("files/root/Welcome.md")).isEqualTo(X);
        assertThat(a.liste("files/root")).hasSize(1);
        for (String p : new String[]{"files/root/neu.md", "/files/root/neu.md", " files/root/neu.md", "FILES/x.md", "neu.md", "andere/x.md"}) {
            assertThatThrownBy(() -> a.schreibe(p, X, null)).as(p).hasMessage(DemoSchranke.NUR_LESEN);
        }
        assertThatThrownBy(() -> a.loesche("files/root/Welcome.md")).hasMessage(DemoSchranke.NUR_LESEN);
        assertThatThrownBy(() -> a.loescheOrdner("files", true)).hasMessage(DemoSchranke.NUR_LESEN);
        assertThatThrownBy(() -> a.legeOrdnerAn("files/root/neu")).hasMessage(DemoSchranke.NUR_LESEN);
        assertThatThrownBy(() -> a.verschiebe("files/root/Welcome.md", "drawio/default/w.drawio")).hasMessage(DemoSchranke.NUR_LESEN);
        assertThatThrownBy(() -> a.verschiebe("drawio/default/a.drawio", "files/root/a.drawio")).hasMessage(DemoSchranke.NUR_LESEN);
        assertThat(roh.liste("files/root")).hasSize(1);
    }

    @Test
    void neitherPathTricksNorHtmlGetIn() {
        assertThatThrownBy(() -> a.schreibe("drawio/../files/root/x.drawio", X, null)).isInstanceOf(IOException.class);
        for (String p : new String[]{"drawio/x.html", "drawio/x.HTM", "drawio/x.svg.html", "drawio/x", "notizen/default/user.html", "notizen/x.svg"}) {
            assertThatThrownBy(() -> a.schreibe(p, X, null)).as(p).hasMessage(DemoSchranke.TYP);
        }
        assertThatThrownBy(() -> a.verschiebe("drawio/default/a.drawio", "drawio/default/a.html")).hasMessage(DemoSchranke.TYP);
        assertThatThrownBy(() -> a.verschiebe("drawio/default", "notizen/default")).hasMessage(DemoSchranke.NUR_LESEN);
    }

    @Test
    void notesAndDiagramsCanBeSavedMovedAndDeleted() {
        assertThatCode(() -> {
            a.schreibe("notizen/default/user.md", X, "text/markdown");
            a.schreibe("notizen/.notizen-probe", X, "text/plain");
            a.schreibe("drawio/default/2-neu.drawio", X, null);
            a.schreibe("drawio/default/2-neu.svg", X, null);
            a.legeOrdnerAn("drawio/default/ordner.v2");
            a.verschiebe("drawio/default/2-neu.drawio", "drawio/default/ordner.v2/2-neu.drawio");
            a.verschiebe("drawio/default/ordner.v2", "drawio/default/ordner");
            a.loesche("drawio/default/2-neu.svg");
            a.loescheOrdner("drawio/default/ordner", true);
        }).doesNotThrowAnyException();
    }

    @Test
    void sizeLimits() throws IOException {
        assertThatThrownBy(() -> a.schreibe("drawio/g.drawio", new byte[DemoSchranke.MAX_DATEI + 1], null)).hasMessage(DemoSchranke.ZU_GROSS);
        byte[] gross = new byte[DemoSchranke.MAX_DATEI];
        for (int i = 0; i < DemoSchranke.MAX_GESAMT / DemoSchranke.MAX_DATEI; i++) {
            roh.schreibe("drawio/f" + i + ".drawio", gross, null);
        }
        assertThatThrownBy(() -> a.schreibe("drawio/voll.drawio", X, null)).hasMessage(DemoSchranke.VOLL);
        assertThat(a.existiert("drawio/voll.drawio")).isFalse();
    }
}
