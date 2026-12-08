#!/bin/bash
# What every script here draws, as the decision on output sets it: a header, a line that shows progress (a bar when
# the work can be counted, else a spinner and the time taken) with the step running, numbers in fixed-width columns,
# lines cut to the width, and a box at the end with the result, the time and the log. Source it; bash 3.2 or later.

WIDTH=96
SPIN='|/-\'
spin_turn=0

# -- name -----... to the width
header() {
    local line="-- $1 "
    while [ ${#line} -lt "$WIDTH" ]; do line="$line-"; done
    printf '%s\n' "$line"
}

# m:ss since a start in SECONDS
elapsed() {
    local seconds=$((SECONDS - $1))
    printf '%d:%02d' $((seconds / 60)) $((seconds % 60))
}

# [#####.....] for done of total, 30 wide
bar() {
    local done=$1 total=$2 filled=0 line='['
    [ "$total" -gt 0 ] && filled=$((done * 30 / total))
    [ "$filled" -le 30 ] || filled=30
    while [ ${#line} -le "$filled" ]; do line="$line#"; done
    while [ ${#line} -le 30 ]; do line="$line."; done
    printf '%s]' "$line"
}

# Rewrites the current line with the next turn of the spinner and the text, cut to the width so it never wraps. Call
# it directly, not in $(...), or the spinner can't turn.
status() {
    local text="${SPIN:spin_turn++%4:1} $1"
    [ ${#text} -le $((WIDTH - 1)) ] || text="${text:0:$((WIDTH - 4))}..."
    printf '\r%-*s' $((WIDTH - 1)) "$text"
}

# Ends a progress line, so what follows starts on a line of its own
done_line() {
    printf '\n'
}

# A box of lines, each cut to fit
box() {
    local edge='+' line
    while [ ${#edge} -lt $((WIDTH + 3)) ]; do edge="$edge-"; done
    edge="$edge+"
    printf '%s\n' "$edge"
    for line in "$@"; do
        [ ${#line} -le "$WIDTH" ] || line="${line:0:$((WIDTH - 3))}..."
        printf '| %-*s |\n' "$WIDTH" "$line"
    done
    printf '%s\n' "$edge"
}
