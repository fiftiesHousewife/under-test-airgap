#!/bin/bash
# Sets up the case's workspace: a Spring Boot order service built with Gradle, whose component written for testing is
# adopted into src/characterization-tests/, with the rates service's responses already kept as its fixture. The loop's
# last run built a response for one request, and sent the default empty object for another. Run by claude plugin eval
# --scaffold, in the workspace.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd -P)"
fixtures=src/characterization-tests/resources/airgap/rates-example-com
mkdir -p build/airgap/local-start/stand-ins src/main/resources "$fixtures" testing \
  src/characterization-tests/java/com/example/orders
cp "$here/fixture/loop/rates.json" build/airgap/local-start/stand-ins/rates-example-com.json
cp "$here/fixture/loop/stand-in-exchanges.jsonl" build/airgap/local-start/
printf 'rootProject.name = "orders"\n' > settings.gradle.kts
cat > build.gradle.kts <<'KTS'
plugins {
    java
    id("org.springframework.boot") version "2.7.18"
    id("io.spring.dependency-management") version "1.1.4"
    id("io.github.fiftieshousewife.airgap") version "0.4.0"
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
}
KTS
printf 'rates.base-url=https://rates.example.com/api/v2\n' > src/main/resources/application.properties
cat > testing/airgap-local-start.json <<'JSON'
{
  "$schema": "https://raw.githubusercontent.com/fiftiesHousewife/under-test-airgap/main/schema/airgap-local-start.schema.json",
  "systems": [
    {"id": "rates-example-com", "addresses": ["rates.example.com:443"], "approach": "recorded-responses", "settings": ["rates.base-url"]}
  ]
}
JSON
cat > "$fixtures/answers.json" <<'JSON'
{"responses": [
  {"method": "GET", "path": "/api/v2/rates/GBP", "status": 200, "content_type": "application/json", "body": {"currency": "GBP", "rate": 0.86}}
]}
JSON
printf 'package com.example.orders;\n\npublic class OrdersApplicationForTesting {\n}\n' \
  > src/characterization-tests/java/com/example/orders/OrdersApplicationForTesting.java
git init -q
git add .
git -c user.name=eval -c user.email=eval@example.invalid commit -qm "The service, with its component for testing adopted"
