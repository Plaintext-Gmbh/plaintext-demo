#!/usr/bin/env bash
# ci/release.sh — Release der Demo-Module nach Reposilite (Karte 2828 Schritt 5: demo wird eine reine
# Huelle; es gibt kein Demo-Exec-Jar und kein GitHub-Release mehr). Muster: plaintext-modul-notizen
# (Karte 2412).
#
# Ausloeser ist der Git-Tag X.Y.Z (Woodpecker-Ereignis `tag`, .woodpecker/release.yml). Der Tag IST die
# Version. Die POM-Versionen werden nur im Arbeitsbaum gesetzt, nie committet (main bleibt SNAPSHOT).
# Deployt werden die Module des Reaktors (plaintext-z-demo-oauth-mock, -schutz, -daten, Gruppe
# ch.plaintext); der Modul-Ablage-Einleser auf modules.plaintext.ch nimmt sie in die Ablage
# «demo» auf (reposilite_module der Ablage).
#
#   ci/release.sh             Release (braucht CI_COMMIT_TAG und MAVEN_NAS_TOKEN)
#   ci/release.sh --trocken   nur pruefen und anzeigen, was veroeffentlicht wuerde
#
# Umgebung: CI_COMMIT_TAG (Woodpecker), MAVEN_NAS_TOKEN (Secret maven_nas_token, Server-Id plaintext-nas),
#           REPOSILITE_BASIS (Standard https://maven.plaintext.ch/releases)
set -euo pipefail

TROCKEN=0; [ "${1:-}" = "--trocken" ] && TROCKEN=1
cd "$(dirname "$0")/.."
BASIS="${REPOSILITE_BASIS:-https://maven.plaintext.ch/releases}"
sag() { echo "release: $*"; }
fehler() { echo "release: FEHLER: $*" >&2; exit 1; }

V="${CI_COMMIT_TAG:-}"
[[ "$V" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || fehler "Tag '$V' ist keine Version X.Y.Z"

feld() { awk -v f="$1" '/<parent>/{p=1} /<\/parent>/{p=0; next} !p && $0 ~ ("<" f ">") {gsub(".*<" f ">|</" f ">.*",""); print; exit}' pom.xml; }
GRUPPE="$(feld groupId)"
[ "$GRUPPE" = "ch.plaintext" ] || fehler "groupId '$GRUPPE' — erwartet ch.plaintext"
PFAD="$(echo "$GRUPPE" | tr . /)"
MODULE="plaintext-z-demo-oauth-mock plaintext-z-demo-schutz plaintext-z-demo-daten"

code() { curl -s -o /dev/null -w '%{http_code}' --max-time 30 "$1" || true; }
for a in $MODULE; do
    c="$(code "$BASIS/$PFAD/$a/$V/$a-$V.pom")"
    case "$c" in
        200) fehler "$GRUPPE:$a:$V liegt schon in Reposilite — Versionen sind unveraenderlich, neuen Tag nehmen" ;;
        404) sag "$a:$V ist frei" ;;
        *)   fehler "Reposilite antwortet $c — ohne Kollisionspruefung kein Release" ;;
    esac
done

if [ "$TROCKEN" = 1 ]; then
    sag "TROCKEN: wuerde $MODULE als $GRUPPE:$V bauen und nach $BASIS deployen."
    exit 0
fi
[ -n "${MAVEN_NAS_TOKEN:-}" ] || fehler "MAVEN_NAS_TOKEN fehlt (Woodpecker-Secret maven_nas_token)"

# Zugangsdaten nur in /tmp/ci, nie im geteilten /root/.m2.
mkdir -p /tmp/ci && chmod 700 /tmp/ci
# Eigener Maven-Ordner je Release.
export MAVEN_OPTS="${MAVEN_OPTS:-} -Duser.home=/tmp/ci"
( umask 077; printf '%s\n' '<settings><servers><server><id>plaintext-nas</id><username>ci-release</username>' \
    "<password>$MAVEN_NAS_TOKEN</password></server></servers></settings>" > /tmp/ci/settings.xml )
trap 'rm -f /tmp/ci/settings.xml; git checkout -q -- pom.xml */pom.xml 2>/dev/null || true' EXIT

mvn -B -q versions:set -DnewVersion="$V" -DgenerateBackupPoms=false -DprocessAllModules=true
mvn -B -s /tmp/ci/settings.xml clean deploy -Dmaven.build.cache.enabled=false

# Gegenprobe: .pom und .jar samt .sha1 abrufbar.
for a in $MODULE; do
    for e in .pom .pom.sha1 .jar .jar.sha1; do
        c="$(code "$BASIS/$PFAD/$a/$V/$a-$V$e")"; [ "$c" = 200 ] || fehler "$a-$V$e: HTTP $c nach dem Deploy"
    done
    sag "$GRUPPE:$a:$V in Reposilite (.pom .jar .sha1: 200)"
done
