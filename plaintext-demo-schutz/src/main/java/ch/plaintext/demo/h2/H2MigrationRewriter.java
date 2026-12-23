package ch.plaintext.demo.h2;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Makes plaintext-root's Flyway migrations (written for PostgreSQL) run on H2 — at load time,
 * only for the demo's H2 database. The migration files themselves stay untouched, so a new root
 * version needs no copy. {@code H2MigrationRewriterTest} runs every migration on the classpath
 * through this class into a fresh H2 and fails as soon as root ships syntax not covered here.
 *
 * <p>The rules only cover what a fresh database needs:
 * <ul>
 *   <li>{@code DO $$ … $$;} blocks repair existing PostgreSQL databases. Their CREATE TABLE and ALTER statements are
 *       kept, guarded by {@code IF [NOT] EXISTS}, and translated where H2 differs; the procedural rest goes.</li>
 *   <li>{@code pg_dump} spelling (Karte 3095, schuetu's baseline): {@code ALTER TABLE ONLY}, identity options,
 *       {@code USING btree}, {@code ::regclass} and {@code ALTER SEQUENCE … OWNED BY}.</li>
 *   <li>Statements using PostgreSQL-only internals ({@code ctid}, {@code setval}, {@code split_part})
 *       only clean up old data and are dropped.</li>
 *   <li>{@code ON CONFLICT … DO NOTHING} is dropped: a fresh database has no conflicting rows.</li>
 *   <li>PL/pgSQL functions ({@code CREATE FUNCTION … $$ … $$}) and the triggers using them are dropped
 *       (Karte 2888: the append-only guard of destructive_action_audit; the service-level guard stays).</li>
 *   <li>Partial indexes: a plain index loses its {@code WHERE}, a partial unique index is dropped
 *       (without the condition it would forbid re-creating a soft-deleted row).</li>
 * </ul>
 */
public final class H2MigrationRewriter {

    private static final Pattern DO_BLOCK = Pattern.compile("(?is)\\bDO\\s+\\$\\$(.*?)\\$\\$\\s*;");
    private static final Pattern EXECUTE = Pattern.compile("(?is)EXECUTE\\s+'((?:[^']|'')*)'\\s*;?");
    private static final Pattern ALTER_TABLE = Pattern.compile("(?is)\\bALTER\\s+TABLE\\s+[^;]+");
    /** H2 has no upsert clause; on a fresh database there is nothing to conflict with. DO UPDATE is left alone (fails loudly). */
    private static final Pattern ON_CONFLICT_DO_NOTHING = Pattern.compile("(?is)\\s+ON\\s+CONFLICT\\s*(\\([^)]*\\))?\\s*DO\\s+NOTHING");
    // Karte 2827: PostgreSQL-Hash (z.B. requirements V1791865750) als H2-HASH; dort sind Zeichenketten UTF-8.
    private static final Pattern PG_SHA256_HEX = Pattern.compile(
            "(?i)encode\\s*\\(\\s*sha256\\s*\\(\\s*convert_to\\s*\\(\\s*([^,()]+?)\\s*,\\s*'UTF8'\\s*\\)\\s*\\)\\s*,\\s*'hex'\\s*\\)");
    // Karte 2888: H2 kennt weder PL/pgSQL-Funktionen noch PostgreSQL-Trigger (EXECUTE FUNCTION, DROP TRIGGER … ON).
    private static final Pattern PG_FUNCTION = Pattern.compile(
            "(?ism)^[ \\t]*CREATE\\s+(?:OR\\s+REPLACE\\s+)?FUNCTION\\b.*?\\$\\$.*?\\$\\$[^;]*;");
    private static final Pattern PG_TRIGGER = Pattern.compile("(?im)^[ \\t]*(?:CREATE|DROP)\\s+TRIGGER\\b[^;]*;");
    private static final Pattern PG_DUMP_IDENTITY = Pattern.compile(
            "(?is)(ALTER\\s+COLUMN\\s+\\w+\\s+)ADD\\s+GENERATED\\s+(BY\\s+DEFAULT|ALWAYS)\\s+AS\\s+IDENTITY\\s*\\([^)]*\\)");
    private static final Pattern PG_SEQUENCE_OWNER = Pattern.compile("(?im)^[ \\t]*ALTER\\s+SEQUENCE\\s+\\S+\\s+OWNED\\s+BY\\b[^;]*;");
    private static final Pattern CREATE_TABLE = Pattern.compile("(?i)^CREATE\\s+TABLE\\s+(?!IF\\s+NOT\\s+EXISTS)");
    private static final Pattern PRIMARY_KEY = Pattern.compile("(?i)\\bPRIMARY\\s+KEY\\b");
    private static final Pattern PG_ONLY =Pattern.compile("(?is)\\bctid\\b|\\bsetval\\s*\\(|\\bpg_get_serial_sequence\\s*\\(|\\bsplit_part\\s*\\(");
    private static final Pattern PARTIAL_INDEX = Pattern.compile("(?is)^CREATE\\s+(UNIQUE\\s+)?INDEX\\b(.*?)\\s+WHERE\\s+.*$");
    private static final Pattern PARTIAL_INDEX_ANYWHERE = Pattern.compile("(?is)CREATE\\s+(UNIQUE\\s+)?INDEX\\b[^;]*\\bWHERE\\b");

    private H2MigrationRewriter() {
    }

    public static String rewrite(String sql) {
        String s = PG_FUNCTION.matcher(sql).replaceAll("-- H2: PL/pgSQL function dropped");
        s = PG_TRIGGER.matcher(s).replaceAll("-- H2: PostgreSQL trigger dropped");
        s = DO_BLOCK.matcher(s).replaceAll(m -> Matcher.quoteReplacement(doBlock(m.group(1))));
        s = ON_CONFLICT_DO_NOTHING.matcher(s).replaceAll("");
        s = PG_DUMP_IDENTITY.matcher(s).replaceAll("$1SET GENERATED $2");
        s = PG_SEQUENCE_OWNER.matcher(s).replaceAll("-- H2: sequence owner dropped");
        s = s.replaceAll("(?i)\\bALTER\\s+TABLE\\s+ONLY\\s+", "ALTER TABLE ").replaceAll("(?i)\\s+USING\\s+btree\\b", "")
                .replace("'::regclass", "'");
        s = PG_SHA256_HEX.matcher(s).replaceAll("LOWER(RAWTOHEX(HASH('SHA-256', $1)))");
        if (!PG_ONLY.matcher(s).find() && !PARTIAL_INDEX_ANYWHERE.matcher(s).find()) {
            return s;
        }
        StringBuilder out = new StringBuilder();
        for (String statement : s.replaceAll("(?m)--.*$", "").split(";")) {
            String t = statement.strip();
            if (t.isEmpty() || PG_ONLY.matcher(t).find()) {
                continue;
            }
            Matcher partial = PARTIAL_INDEX.matcher(t);
            if (partial.matches()) {
                if (partial.group(1) != null) {
                    continue;
                }
                t = "CREATE INDEX" + partial.group(2);
            }
            out.append(t).append(";\n");
        }
        return out.toString();
    }

    /** The CREATE TABLE and ALTER TABLE statements of a DO block (plain or via EXECUTE '…'), made idempotent for H2. */
    private static String doBlock(String body) {
        List<String> statements = new ArrayList<>();
        Matcher execute = EXECUTE.matcher(body);
        while (execute.find()) {
            statements.add(execute.group(1).replace("''", "'"));
        }
        Matcher alter = ALTER_TABLE.matcher(EXECUTE.matcher(body).replaceAll(""));
        while (alter.find()) {
            statements.add(alter.group());
        }
        StringBuilder out = new StringBuilder("-- H2: DO block reduced to its CREATE TABLE and ALTER statements\n");
        for (String st : statements) {
            if (CREATE_TABLE.matcher(st.strip()).lookingAt()) {
                out.append(CREATE_TABLE.matcher(st.strip()).replaceFirst("CREATE TABLE IF NOT EXISTS ")).append(";\n");
                continue;
            }
            if (st.contains("%I")) {
                continue;   // format('… %I', name): the name only exists at run time
            }
            // "add a primary key if there is none" cannot be expressed in H2; on a fresh database the
            // tables that need one got it in CREATE TABLE.
            if (ALTER_TABLE.matcher(st).lookingAt() && !PRIMARY_KEY.matcher(st).find()) {
                out.append(h2Alter(st.strip())).append(";\n");
            }
        }
        return out.toString();
    }

    static String h2Alter(String alter) {
        return alter
                .replaceAll("(?i)^ALTER\\s+TABLE\\s+(?!IF\\s+EXISTS)", "ALTER TABLE IF EXISTS ")
                .replaceAll("(?i)ALTER\\s+COLUMN\\s+(?!IF\\s+EXISTS)", "ALTER COLUMN IF EXISTS ")
                .replaceAll("(?i)DROP\\s+COLUMN\\s+(?!IF\\s+EXISTS)", "DROP COLUMN IF EXISTS ")
                .replaceAll("(?i)ADD\\s+COLUMN\\s+(?!IF\\s+NOT\\s+EXISTS)", "ADD COLUMN IF NOT EXISTS ")
                .replaceAll("(?i)ADD\\s+GENERATED\\s+BY\\s+DEFAULT\\s+AS\\s+IDENTITY", "SET GENERATED BY DEFAULT")
                .replaceAll("(?i)ADD\\s+GENERATED\\s+ALWAYS\\s+AS\\s+IDENTITY", "SET GENERATED ALWAYS");
    }
}
