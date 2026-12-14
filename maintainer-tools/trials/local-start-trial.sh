#!/bin/bash
# Runs the local-start loop on a real Gradle project that applies the airgap plugin, for a trial: builds the module
# first with a progress bar, its output in a file, then runs airgapLocalStart with only airgap's lines on screen, and
# keeps each run's console and build log, numbered, in the results folder.
#
#   local-start-trial.sh [-x <task>] [-D<property>] [--<option>] [-P<property>]... <project folder> <module> [results]
#
# -x skips a task in both builds, such as a code generator whose output is already there. -D sets a system property in
# both builds, such as one a project's settings read to leave out a plugin the machine can't download, and a Gradle
# option such as --offline goes to both builds too. -P sets a
# property for the loop alone, such as -Pairgap.createsOnly to measure the creates. The results folder defaults
# to airgap-trial-results/<project folder's name> in the current folder. Set JAVA_HOME, and any settings the
# application reads from the environment, before running it.
set -u

skips=()
properties=()
while [ "${1:-}" = "-x" ] || [ "${1#-[PD]}" != "${1:-}" ] || [ "${1#--}" != "${1:-}" ]; do
    if [ "$1" = "-x" ]; then
        skips+=(-x "$2")
        shift 2
    elif [ "${1#-P}" = "$1" ]; then
        skips+=("$1")
        shift
    else
        properties+=("$1")
        shift
    fi
done
if [ $# -lt 2 ]; then
    sed -n '6p' "$0" | sed 's/^# *//'
    exit 2
fi
project="$(cd "$1" && pwd)" || exit 2
module="$2"
name="$(basename "$project")"
results="$(mkdir -p "${3:-airgap-trial-results/$name}" && cd "${3:-airgap-trial-results/$name}" && pwd)"
prefix="${module%:}"
folder="$project/$(echo "${module#:}" | tr ':' '/')"

[ -t 1 ] && clear
cd "$project" || exit 2
run=$(($(ls "$results" | grep -c '^local-start-') + 1))

. "$(dirname "$0")/../console/progress.sh"

# Runs a Gradle build with its output in a file, drawing a bar of the tasks started against those a dry run lists.
# Gradle names a task when it starts, so the last one can sit at 100% while it runs; the spinner, the clock and the
# task's name show it is still going.
build_with_a_bar() {
    local file="$1"; shift
    local started=$SECONDS count="$file.tasks"
    ./gradlew -m --console=plain "$@" > "$count" 2>/dev/null &
    local counting=$!
    while kill -0 "$counting" 2>/dev/null; do
        status "$(elapsed "$started")  counting the tasks"
        sleep 0.25
    done
    local total
    total=$(grep -c ' SKIPPED$' "$count")
    rm -f "$count"
    [ "$total" -gt 0 ] || total=1
    ./gradlew --console=plain --warning-mode none "$@" > "$file" 2>&1 &
    local pid=$!
    while kill -0 "$pid" 2>/dev/null; do
        local finished current
        finished=$(grep -c '^> Task ' "$file")
        [ "$finished" -le "$total" ] || finished=$total
        current=$(grep '^> Task ' "$file" | tail -1 | cut -d' ' -f3)
        status "$(elapsed "$started") $(bar "$finished" "$total") $(printf '%3d%% %4d/%-4d' \
            $((finished * 100 / total)) "$finished" "$total") $current"
        sleep 0.25
    done
    wait "$pid"
    local result=$?
    done_line
    return $result
}

header "local start: $name, run $run"
build="$results/build-$run.log"
if ! build_with_a_bar "$build" "${skips[@]+"${skips[@]}"}" "$prefix:classes"; then
    box "the build of $name failed" "log: $build"
    exit 1
fi
echo "starting the local loop: Gradle is configuring $name"
# -q shows only airgap's lines, which the loop draws itself, and Gradle's status line; one worker draws one status
# line, and with no pipe Gradle keeps its live console
./gradlew -q --warning-mode none --max-workers=1 "${skips[@]+"${skips[@]}"}" \
    "${properties[@]+"${properties[@]}"}" "$prefix:airgapLocalStart"
exit_status=$?
log="$results/local-start-$run.log"
cp "$folder/build/airgap/local-start/console.txt" "$log" 2>/dev/null
box "local loop $run: exit $exit_status" "console  $log" "build    $build" "files    $folder/build/airgap/local-start/"
exit $exit_status
