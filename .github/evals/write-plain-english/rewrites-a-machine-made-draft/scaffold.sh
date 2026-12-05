#!/bin/bash
# Sets up the case's workspace: a draft full of the habits the write-plain-english skill names. Run by claude plugin
# eval --scaffold, in the workspace.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd -P)"
mkdir -p docs
cp "$here/fixture/stand-ins.md" docs/stand-ins.md
