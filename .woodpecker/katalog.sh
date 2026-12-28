#!/usr/bin/env bash
# KOPIE von Plaintext-Gmbh/plaintext-modul-ablage ci/katalog.sh @ 05dd6201a806 (Karte 2389, chef 391/392) - Aenderungen DORT,
# dann hierher kopieren (wie registry.sh je App). Hier laeuft sie im Tag-Lauf nur fuer die eigenen Module.
# ci/katalog.sh — Karte 2389 Teil B: legt je Modulversion in Reposilite (releases) die Begleitdatei
# <a>-<v>-modul.txt ab: die eigenen Bibliotheken des Moduls (transitiv, compile/runtime, ohne provided und ohne andere
# Module) samt sha256. modules (ReposiliteEinleser) holt die Jars danach aus /central, prueft die sha256 und signiert.
# Die Modul-Repos bleiben unveraendert; eine Version bekommt ihre Begleitdatei einmal (Reposilite: kein Ueberschreiben).
#
# Aufloesung wie ci/registry.sh: mvn dependency:list, aber gegen eine Wegwerf-POM mit genau dieser Abhaengigkeit.
# Alles Maven-Central-Material laeuft ueber den Proxy maven.plaintext.ch/central - das fuellt dessen Cache, aus dem
# modules liest. Die sha256 kommt aus dem von Maven geprueften (Pruefsumme von Central) lokalen Jar.
#
# Umgebung: REPOSILITE_KATALOG (<name>:<geheim>, Woodpecker-Secret reposilite_katalog: schreiben nur
#           /releases/ch/plaintext, lesen /central), REPOSILITE_BASIS (Standard https://maven.plaintext.ch),
#           KATALOG_MODULE (optional, Leerzeichen-Liste; sonst alle plaintext-modul-* in releases ausser *-parent
#           plus KATALOG_ZUSATZ),
#           KATALOG_ZUSATZ (Leerzeichen-Liste weiterer Module mit anderem Namen, z. B. fwtool: plaintext-fwtool-basis,
#           plaintext-z-*; nur Module, deren POM die Huellen-Bibliotheken provided bezieht),
#           KATALOG_LETZTE (Standard 5: nur die neuesten Versionen je Modul),
#           KATALOG_TROCKEN=1 (nichts hochladen, nur ausgeben).
set -euo pipefail
BASIS="${REPOSILITE_BASIS:-https://maven.plaintext.ch}"
TROCKEN="${KATALOG_TROCKEN:-0}"
LETZTE="${KATALOG_LETZTE:-5}"
sag() { echo "katalog: $*"; }
fehler() { echo "katalog: FEHLER: $*" >&2; exit 1; }
[ -n "${REPOSILITE_KATALOG:-}" ] || [ "$TROCKEN" = 1 ] || fehler "REPOSILITE_KATALOG fehlt (Woodpecker-Secret reposilite_katalog)"

A="$(mktemp -d)"
trap 'rm -rf "$A"' EXIT
umask 077
if [ -n "${REPOSILITE_KATALOG:-}" ]; then
    printf 'machine %s login %s password %s\n' "$(echo "$BASIS" | cut -d/ -f3)" \
        "${REPOSILITE_KATALOG%%:*}" "${REPOSILITE_KATALOG#*:}" > "$A/netrc"
fi
# Alles von Central ueber den Proxy (Cache fuer modules); releases fuer die eigenen Module und den root-Parent.
cat > "$A/settings.xml" <<EOF
<settings><mirrors><mirror><id>central-proxy</id><mirrorOf>central</mirrorOf><url>$BASIS/central</url></mirror></mirrors>
<profiles><profile><id>plaintext</id><repositories><repository><id>plaintext-nas</id><url>$BASIS/releases</url>
<snapshots><enabled>false</enabled></snapshots></repository></repositories></profile></profiles>
<activeProfiles><activeProfile>plaintext</activeProfile></activeProfiles></settings>
EOF
code() { curl -s -o /dev/null -w '%{http_code}' --max-time 30 "$1" || true; }

if [ -n "${KATALOG_MODULE:-}" ]; then
    MODULE="$KATALOG_MODULE"
else
    MODULE="$(curl -sf --max-time 60 "$BASIS/api/maven/details/releases/ch/plaintext" \
        | grep -oE '"name":"plaintext-modul-[a-z0-9-]+"' | cut -d'"' -f4 | grep -v -- '-parent$' | sort -u) ${KATALOG_ZUSATZ:-}"
fi
neu=0; uebrig=0; fehlt=0
for a in $MODULE; do
    meta="$(curl -sf --max-time 30 "$BASIS/releases/ch/plaintext/$a/maven-metadata.xml" || true)"
    [ -n "$meta" ] || continue
    # Nur die neuesten LETZTE Versionen, von der neuesten an; hat eine schon ihre Begleitdatei, sind die aelteren
    # erledigt oder bleiben aussen vor (z. B. fwtool 1.44-1.48 ohne provided) - ein Lauf bleibt so kurz.
    for v in $(echo "$meta" | grep -oE '<version>[0-9]+(\.[0-9]+)*</version>' | sed 's/<[^>]*>//g' | sort -V | tail -n "$LETZTE" | tac); do
        d="$BASIS/releases/ch/plaintext/$a/$v"
        [ "$(code "$d/$a-$v-modul.txt")" = 200 ] && { uebrig=$((uebrig + 1)); continue; }
        [ "$(code "$d/$a-$v.jar")" = 200 ] || continue   # z. B. reine POM-Projekte
        # Schnelle Vorpruefung: die eigene Parent-Kette (ch.plaintext, bis zum root-Parent ch.plaintext.v2) muss ganz in
        # releases liegen, sonst scheitert Maven ohnehin (fwtool ohne plaintext-fwtool-parent; Altbestand v1 mit
        # ch.plaintext:plaintext-root-parent:1.x von GitHub Packages) - dann ohne Maven-Lauf ueberspringen.
        pom="$d/$a-$v.pom"; luecke=""
        for _ in 1 2 3 4; do
            p="$(curl -sf --max-time 30 "$pom" | tr -d '\n' | grep -oE '<parent>.*</parent>' | head -1 || true)"
            [ -n "$p" ] || break   # kein <parent> (oder POM nicht lesbar): Maven entscheidet (Review claude1, pipefail)
            pg="$(echo "$p" | grep -oE '<groupId>[^<]*' | head -1 | cut -d'>' -f2 || true)"
            [ "$pg" = ch.plaintext ] || break
            pa="$(echo "$p" | grep -oE '<artifactId>[^<]*' | head -1 | cut -d'>' -f2 || true)"
            pv="$(echo "$p" | grep -oE '<version>[^<]*' | head -1 | cut -d'>' -f2 || true)"
            [ -n "$pa" ] && [ -n "$pv" ] || { luecke="$pa:$pv (Parent unvollstaendig)"; break; }
            pom="$BASIS/releases/ch/plaintext/$pa/$pv/$pa-$pv.pom"
            [ "$(code "$pom")" = 200 ] || { luecke="$pa:$pv"; break; }
        done
        if [ -n "$luecke" ]; then
            sag "$a $v: Parent $luecke fehlt in releases, keine Begleitdatei"; fehlt=$((fehlt + 1)); continue
        fi
        cat > "$A/pom.xml" <<EOF
<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>
<groupId>ch.plaintext.katalog</groupId><artifactId>katalog</artifactId><version>1</version><packaging>pom</packaging>
<dependencies><dependency><groupId>ch.plaintext</groupId><artifactId>$a</artifactId><version>$v</version></dependency></dependencies>
</project>
EOF
        rm -f "$A/deps.txt"
        # -C (Review claude1): eine falsche Pruefsumme von Central bricht ab, statt nur zu warnen.
        # Eigenes lokales Repository: ein geteiltes ~/.m2 traegt Spuren anderer Repository-Ids und laesst die Aufloesung scheitern.
        if ! timeout 300 mvn -B -q -C -s "$A/settings.xml" -f "$A/pom.xml" -Dmaven.repo.local="$A/repo" dependency:list -DoutputAbsoluteArtifactFilename=true \
                -DoutputFile="$A/deps.txt" -Dmaven.build.cache.enabled=false >"$A/mvn.log" 2>&1; then
            sag "$a $v: Aufloesung gescheitert, keine Begleitdatei ($(tail -n 3 "$A/mvn.log" | tr '\n' ' ' | cut -c1-300))"
            fehlt=$((fehlt + 1)); continue
        fi
        {
            echo "plaintext-modul-begleit 1"
            echo "# Karte 2389: eigene Bibliotheken von ch.plaintext:$a:$v (ci/katalog.sh, plaintext-modul-ablage)"
            { grep -E ':(compile|runtime):' "$A/deps.txt" || true; } | sed 's/^ *//; s/ .*//' | while IFS=: read -r g art typ ver scope pfad rest; do
                [ "$g:$art" = "ch.plaintext:$a" ] && continue
                case "$g:$art" in ch.plaintext:plaintext-modul-*|ch.plaintext:plaintext-z-*) continue ;; esac
                [ -z "$rest" ] && [ -n "$pfad" ] && [ "$typ" = jar ] || { echo "UNGUELTIG $g:$art:$typ:$ver"; continue; }
                case "$g" in ch.plaintext*) echo "UNGUELTIG $g:$art (liefert die Huelle, gehoert provided)"; continue ;; esac
                [[ "$ver" =~ ^[0-9][A-Za-z0-9._-]*$ && "$ver" != *-SNAPSHOT ]] || { echo "UNGUELTIG $g:$art:$ver"; continue; }
                echo "bibliothek $g:$art:$ver sha256=$(sha256sum "$pfad" | cut -d' ' -f1)"
            done
        } > "$A/modul.txt"
        if grep -q '^UNGUELTIG' "$A/modul.txt"; then
            sag "$a $v: keine Begleitdatei, $(grep '^UNGUELTIG' "$A/modul.txt" | head -3 | tr '\n' ' ')"
            fehlt=$((fehlt + 1)); continue
        fi
        if [ "$TROCKEN" = 1 ]; then
            sag "TROCKEN $a $v: $(grep -c '^bibliothek' "$A/modul.txt") Bibliothek(en)"; { grep '^bibliothek' "$A/modul.txt" || true; } | sed 's/^/  /'
            neu=$((neu + 1)); continue
        fi
        sha1sum "$A/modul.txt" | cut -d' ' -f1 > "$A/modul.txt.sha1"
        schon=0
        for f in modul.txt modul.txt.sha1; do
            c="$(curl -s --netrc-file "$A/netrc" -o /dev/null -w '%{http_code}' --max-time 60 -T "$A/$f" "$d/$a-$v-$f")"
            # 409: ein gleichzeitiger Lauf war schneller (Reposilite ueberschreibt nie) - kein Fehler (Review claude1).
            if [ "$c" = 409 ]; then schon=1; continue; fi
            [ "$c" = 200 ] || [ "$c" = 201 ] || fehler "$a $v: Hochladen $f gab HTTP $c"
        done
        if [ "$schon" = 1 ]; then sag "$a $v: schon von einem anderen Lauf abgelegt"; uebrig=$((uebrig + 1)); continue; fi
        sag "$a $v: Begleitdatei abgelegt, $(grep -c '^bibliothek' "$A/modul.txt") Bibliothek(en)"
        neu=$((neu + 1))
    done
done
sag "fertig: $neu neu, $uebrig schon vorhanden, $fehlt ohne Begleitdatei"
