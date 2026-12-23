# plaintext-demo

Modulele repository for the public demo on [plaintext-root](https://github.com/Plaintext-Gmbh/plaintext-root).

**Live:** https://demo.plaintext.ch (reset every night) · **About:** https://plaintext.ch/en/demo/

Since Karte 2828 (Schritt 5, 10.12.2026) the demo is a **pure hull**: demo.plaintext.ch runs the
plaintext-root webapp as a Blue-Green instance with an embedded H2 database, and this repository
provides the demo modules that the instance loads at runtime. The former standalone demo
application (`plaintext-demo-webapp`, `./start.sh`, GitHub-Release-Jar) is gone — the hull, the
runtime module selection and the H2-per-slot copy live in `Plaintext-Gmbh/plaintext-config`
(`plaintext-demo/`), the rollout runs over `bg-deploy`.

## Sign in

| User | Password | Sees |
|------|----------|------|
| `root` | `root` | everything, can switch between the tenants `default` and `extra` |
| `admin` | `admin` | administrator of tenant `default` |
| `user` | `user` | regular user of tenant `default` |
| `extra` | `extra` | administrator of tenant `extra` — different data |

The login goes straight to the **demo IdP**: the built-in OAuth2/OIDC server
(`plaintext-z-demo-oauth-mock`), standing in for Keycloak. The UI is English; switch to German in the
user settings. (Die frueheren Login-Profile form/oidc fuer Selbsthoster sind mit der Webapp entfernt.)

## Modules

| Module | Purpose |
|--------|---------|
| `plaintext-demo-oauth-mock` | Built-in OAuth2/OIDC server (Spring Authorization Server) with configurable users and Keycloak-shaped endpoints below `/oauth-mock` |
| `plaintext-demo-daten` | Fills an empty database: users, tenants, the OIDC configuration, sample rows, a sample note per account; registers the demo's file store, writes the sample files and the sample diagrams, and the nightly reset (Karte 2096) |
| `plaintext-demo-schutz` | The demo protections (`guard`): the write guard, the blocked-pages filter and the outbound guard are always on in the profile `prod`. Also H2 as the database (`h2`). No sample data, so other public demos can use it |
| [`plaintext-modul-demo`](https://github.com/Plaintext-Gmbh/plaintext-modul-demo) (dependency, from Reposilite) | The demo table — every variant of root's configurable table `pt:tableSettings` |

**H2 instead of PostgreSQL.** plaintext-root writes its Flyway migrations for PostgreSQL. The demo
reads them through `H2MigrationRewriter` at load time (only on H2; the files stay unchanged), and
`H2MigrationRewriterTest` runs every migration on the classpath into a fresh H2 — it fails as soon
as root ships syntax the adapter does not cover. The H2 driver travels with `plaintext-demo-schutz`
(`bibliotheken=` of the module index line).

**Notes module.** The demo loads [plaintext-modul-notizen](https://github.com/Plaintext-Gmbh/plaintext-modul-notizen)
(from Reposilite) as an example of an installable module (menu, dashboard tile, settings page, four
languages): notes with autosave, a mini editor and their own window. The notes are Markdown files in
a plaintext-root file store of type «Local file» (`LokaleDateiAblage`) below
`${DEMO_DATA_DIR}/ablagen`; the nightly reset empties that folder and every account gets its sample
note back.

**Files and diagrams (Karte 3032).** Notes, files and diagrams share one file store, a folder in the slot's own data
directory; there is no connection to any other storage. Every write goes through `DemoSchranke`: only notes (`.md`) and
diagrams (`.drawio`, `.svg`, `.png`, libraries `.xml`), at most 2 MB per file, 50 MB and 2000 entries in total. Tools ›
Files is read-only for visitors, so nobody can publish files or HTML here. Public links are refused by the write guard.
`DemoDateien` adds the sample files (account `root`, role `files`), the store setting and the sample diagrams for both
tenants at every start if they are missing. Four of them belong to the made-up project «Bike shop» and fill the page
«Projekt im Raum» (Karte 3108).

**Nightly reset.** A cron outside the demo (`plaintext-devops/demo-reset`) stops the container, leaves the marker
`.reset-requested` in its data directory and starts it again; before the JVM starts, the slot's start.sh deletes the H2
files and the file stores, and Flyway and the demo data build a fresh database. The former in-app job
(`demo.reset.cron`) still exists, but is off by default.

## CI and release

Woodpecker (ci.plaintext.ch) builds every pull request and push to `main`
(`.woodpecker/build.yml`). A tag `X.Y.Z` runs `ci/release.sh` (`.woodpecker/release.yml`): it
deploys the modules to Reposilite (https://maven.plaintext.ch/releases, no login for reading); the
module-registry indexer on modules.plaintext.ch takes them into the Ablage «demo». An existing
version is never overwritten — take a new tag. Dry run: `CI_COMMIT_TAG=X.Y.Z ci/release.sh --trocken`.

## License

[MPL-2.0](LICENSE), like plaintext-root.
