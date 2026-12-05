#!/bin/sh
# Runs any Maven build's tests under the airgap agent, without changing that build:
#
#   /path/to/airgap-mvn.sh test            (any Maven goals and settings, as you'd give mvn)
#
# It fetches the airgap Maven extension, the agent and the JUnit listener with Maven's own dependency plugin, into a
# folder of its own that only you can read, made for this run and removed after it, and then runs the build's ./mvnw
# (or mvn, if it has none) with the three jars named in -Dmaven.ext.class.path. Each jar is named exactly, by artifact
# and version, so no other file in the folder is run. The extension adds the agent to every module's Surefire,
# Failsafe, spring-boot:run and exec:exec runs, in memory; the build's poms don't change. Each run's report goes to
# <module>/target/airgap/<plugin>-<execution>/calls.jsonl; no report means no risky calls.
#
# Settings, as environment variables:
#   AIRGAP_VERSION     the version to fetch
#   AIRGAP_REPOSITORY  a repository to fetch from as well as Maven Central (a company's own, say)
#   AIRGAP_JARS        a folder that already holds the three jars, so nothing is fetched
#   AIRGAP_SHA256      a file of the jars' SHA-256 sums, as `shasum -a 256` or `sha256sum` writes them, one line each:
#                      "<sum>  <jar's file name>". A jar whose sum isn't in the file isn't run
set -eu

version="${AIRGAP_VERSION:-0.4.0}"
group="io.github.fiftieshousewife.airgap"
artifacts="airgap-maven-extension airgap-agent airgap-junit"

if [ -f ./mvnw ]; then
    mvn="sh ./mvnw"
else
    mvn="mvn"
fi

sum_of() {
    if command -v sha256sum >/dev/null 2>&1; then
        sha256sum "$1" | cut -d ' ' -f 1
    else
        shasum -a 256 "$1" | cut -d ' ' -f 1
    fi
}

if [ -n "${AIRGAP_JARS:-}" ]; then
    jars="$AIRGAP_JARS"
else
    # mktemp makes the folder new, with a name nobody can guess, readable by you alone: a folder with a fixed name in
    # the shared temporary folder could be made first by someone else on the machine, with their own jars in it.
    jars=$(mktemp -d "${TMPDIR:-/tmp}/airgap-maven.XXXXXX")
    trap 'rm -rf "$jars"' EXIT
    trap 'exit 130' HUP INT TERM
    for artifact in $artifacts; do
        # shellcheck disable=SC2086
        $mvn -B -q org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy \
            "-Dartifact=$group:$artifact:$version" "-DoutputDirectory=$jars" \
            ${AIRGAP_REPOSITORY:+"-DremoteRepositories=$AIRGAP_REPOSITORY"}
    done
fi

path=""
for artifact in $artifacts; do
    jar="$jars/$artifact-$version.jar"
    if [ ! -f "$jar" ]; then
        echo "airgap: no $artifact-$version.jar in $jars" >&2
        exit 1
    fi
    sum=$(sum_of "$jar")
    if [ -n "${AIRGAP_SHA256:-}" ] && ! grep -q "^$sum  $artifact-$version.jar\$" "$AIRGAP_SHA256"; then
        echo "airgap: $jar has the SHA-256 sum $sum, which $AIRGAP_SHA256 doesn't list for it: not run" >&2
        exit 1
    fi
    echo "airgap: running $artifact-$version.jar, SHA-256 $sum" >&2
    path="${path:+$path:}$jar"
done

# Not exec, so the folder is removed when Maven ends
# shellcheck disable=SC2086
$mvn "-Dmaven.ext.class.path=$path" "$@"
