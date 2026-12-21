#!/bin/bash
# Times path reading for one handler with an earlier commit's code and with the working tree's, in turn, back to back,
# so a change's cost is measured on the same machine at the same moment. Each run is recorded with JFR, and stopped
# at the time limit. The earlier commit is built from a git archive copy, so the working tree is left as it is.
#
#   compare-path-reading.sh <commit> <class folders file> <owner> <method> <descriptor> [runs] [results]
#
# The class folders file lists the application's class folders, as WritePathsProgram reads it. Runs defaults to 2 of
# each; results to $TMPDIR/compare-path-reading. GRADLE_ARGS adds options to both builds, such as -Psandbox and the
# JDKs' homes. Run it on mains power, with nothing else heavy running.
set -eu

if [ $# -lt 5 ]; then
    sed -n '2,11p' "$0"
    exit 2
fi
commit=$1 folders=$(cd "$(dirname "$2")" && pwd)/$(basename "$2") owner=$3 method=$4 descriptor=$5
runs=${6:-2}
results=${7:-${TMPDIR:-/tmp}/compare-path-reading}
repo=$(cd "$(dirname "$0")/../.." && pwd)
earlier=$results/$commit
limit=130
java=${JAVA_HOME:?Set JAVA_HOME to a JDK of 17 or later}/bin/java
module=airgap-test-bench/constraints
classes=$module/build/classes/java/main

mkdir -p "$results"
if [ ! -d "$earlier/$classes" ]; then
    echo "building $commit in $earlier"
    rm -rf "$earlier" && mkdir -p "$earlier"
    git -C "$repo" archive "$commit" | tar -x -C "$earlier"
    (cd "$earlier" && ./gradlew -q ":${module//\//:}:classes" ${GRADLE_ARGS:-} < /dev/null) \
        > "$results/build-$commit.log" 2>&1
fi
echo "building the working tree"
(cd "$repo" && ./gradlew -q ":${module//\//:}:classes" ":${module//\//:}:pathReadingClasspath" ${GRADLE_ARGS:-} \
    < /dev/null) > "$results/build-working-tree.log" 2>&1
libraries=$(tr ':' '\n' < "$repo/$module/build/path-reading-classpath.txt" | grep '\.jar$' | paste -sd: -)

now() {
    perl -MTime::HiRes=time -e 'printf "%.2f", time'
}

# run <name> <repo copy> <n>: path reading once, printing its time in seconds
run() {
    local start
    start=$(now)
    timeout "$limit" "$java" -XX:StartFlightRecording=filename="$results/$1-$3.jfr",dumponexit=true,duration=120s \
        -Xss64m -Xmx8g -cp "$2/$classes:$2/airgap-test-bench/stand-in-servers/build/classes/java/main:$libraries" \
        io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook.WritePathsProgram \
        "$folders" "$owner" "$method" "$descriptor" "$results/$1-$3.paths" > "$results/$1-$3.log" 2>&1 \
        || echo "$1 run $3 failed or reached the limit of $limit s: see $results/$1-$3.log"
    echo "$1 run $3: $(perl -e "printf '%.1f', $(now) - $start") s"
}

for n in $(seq 1 "$runs"); do
    run "$commit" "$earlier" "$n"
    run working-tree "$repo" "$n"
done
echo "recordings, logs and paths files in $results"
