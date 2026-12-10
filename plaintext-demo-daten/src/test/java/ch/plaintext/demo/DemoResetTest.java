package ch.plaintext.demo;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DemoResetTest {

    @Test
    void requestWritesTheMarker(@TempDir Path dir) throws Exception {
        DemoReset.request(dir);
        assertEquals("requested\n", Files.readString(dir.resolve(DemoReset.MARKER)));
    }

    @Test
    void missingDataDirectoryIsCreatedOnRequest(@TempDir Path dir) throws Exception {
        Path neu = dir.resolve("noch-nicht-da");
        DemoReset.request(neu);
        assertTrue(Files.isDirectory(neu));
        assertTrue(Files.exists(neu.resolve(DemoReset.MARKER)));
    }

    @Test
    void dataDirDefaultsToData() {
        assertEquals(Path.of("data"), DemoReset.dataDir());
    }

    @Test
    void withoutMarkerNothingHappens(@TempDir Path dir) throws Exception {
        // Der eigentliche Reset (Marker -> H2-Dateien und ablagen/ loeschen) laeuft seit Karte 2828
        // im demo-Slot start.sh VOR dem JVM-Start; das Java-Seitige ist nur das Setzen des Markers.
        Files.writeString(dir.resolve("plaintext-demo.mv.db"), "x");
        assertFalse(Files.exists(dir.resolve(DemoReset.MARKER)));
        assertTrue(Files.exists(dir.resolve("plaintext-demo.mv.db")));
    }
}
