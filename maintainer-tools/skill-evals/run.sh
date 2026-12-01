#!/usr/bin/env bash
# Runs the skill evals in .github/evals with claude plugin eval: several runs with this repo's skills and as many
# without, in fresh sessions, each checked against the case's known answers.
#
#   maintainer-tools/skill-evals/run.sh                      # every case, five runs each way
#   maintainer-tools/skill-evals/run.sh sorts-every-call     # one case
#   RUNS=1 WITHOUT=no maintainer-tools/skill-evals/run.sh sorts-every-call   # one run, with the skills only
#
# Run it in your own terminal, not inside an AI assistant's sandbox: the eval starts its own sessions. It spends
# tokens on your account, or your plan's usage on a Claude subscription; MAX_COST_USD (default 20) is a hard ceiling
# on the cost the eval estimates at API prices. Runs use Sonnet unless MODEL names another (MODEL=default for Claude
# Code's own). The eval lets its sessions read only the plugin's folder and takes no symbolic links, so it runs on a
# clean copy of this repo (its tracked and new files, nothing git ignores) with the cases moved to evals/. Results go
# to .github/evals/results/, which isn't committed.
set -euo pipefail

root="$(cd "$(dirname "$0")/../.." && pwd)"
results="$root/.github/evals/results"
mkdir -p "$results"
json="$results/$(date -u +%Y%m%dT%H%M%SZ).json"

copy="$(mktemp -d "${TMPDIR:-/tmp}/airgap-evals.XXXXXX")"
(cd "$root" && git ls-files -co --exclude-standard | while IFS= read -r f; do
  [ -f "$f" ] && [ ! -L "$f" ] && printf '%s\n' "$f"; done | rsync -a --files-from=- . "$copy")
mv "$copy/.github/evals" "$copy/evals"
for disabled in "$copy"/evals/*/*/DISABLED.md; do
  [ -f "$disabled" ] || continue
  echo "Skipping $(basename "$(dirname "$disabled")"): $(head -1 "$disabled")" >&2
  rm -rf "$(dirname "$disabled")"
done

options=()
if [ "$#" -gt 0 ]; then options+=(--case "$1"); fi
if [ -n "${RUNS:-}" ]; then options+=(--runs "$RUNS"); fi
if [ "${WITHOUT:-yes}" = "no" ]; then options+=(--ablation none); fi
model="${MODEL:-sonnet}"
if [ "$model" != "default" ]; then options+=(--model "$model"); fi

echo "== Running the skill evals with $model on a copy of the repo in $copy; results go to $json"
cd "$copy"
claude plugin eval . ${options[@]+"${options[@]}"} --scaffold --trust-plugin --allow-tools Bash Write Edit \
  --no-publish --keep-temp --max-cost-usd "${MAX_COST_USD:-20}" --json "$json"
