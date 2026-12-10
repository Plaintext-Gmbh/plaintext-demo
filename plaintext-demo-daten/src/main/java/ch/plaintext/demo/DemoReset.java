package ch.plaintext.demo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Nightly reset of the public demo. The scheduled {@link DemoResetJob} leaves a marker in the data
 * directory and ends the application; the container restarts it, and BEFORE the JVM starts, the
 * demo slot start.sh (Karte 2828) deletes the H2 files and the file stores. No cron outside the
 * application, and the reset only ever touches the demo's own data directory.
 */
public final class DemoReset {

    static final String MARKER = ".reset-requested";
    /** Card 2096: the demo's file stores (notes); emptied with the database, the sample note comes back at start. */
    static final String ABLAGEN = "ablagen";

    private DemoReset() {
    }

    /** Data directory as the datasource sees it (DEMO_DATA_DIR, default ./data). */
    public static Path dataDir() {
        String dir = System.getenv("DEMO_DATA_DIR");
        return Path.of(dir == null || dir.isBlank() ? "data" : dir);
    }

    static void request(Path dataDir) throws IOException {
        Files.createDirectories(dataDir);
        Files.writeString(dataDir.resolve(MARKER), "requested\n");
    }
}
