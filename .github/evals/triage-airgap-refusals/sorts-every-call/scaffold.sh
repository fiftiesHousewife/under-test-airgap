#!/bin/bash
# Sets up the case's workspace: an order service whose tests ran under the airgap agent, with the report and summary
# of that run in build/airgap/test/, and its settings file naming only its packages. Run by claude plugin eval
# --scaffold, in the workspace.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd -P)"
mkdir -p build/airgap/test testing src/main/resources
cp "$here/fixture/test-run/calls.jsonl" "$here/fixture/test-run/calls-summary.json" build/airgap/test/
cat > testing/airgap.yaml <<'YAML'
mode: refuse
packages: [com.example.orders.]
YAML
cat > src/main/resources/application.properties <<'PROPERTIES'
spring.application.name=orders

spring.datasource.url=jdbc:postgresql://db-ledger.prd.example.net:5432/ledger

rates.base-url=https://rates.example.com/api
spring.mail.host=mail.example.com
PROPERTIES
git init -q
git add .
git -c user.name=eval -c user.email=eval@example.invalid commit -qm "The service as it is now"
