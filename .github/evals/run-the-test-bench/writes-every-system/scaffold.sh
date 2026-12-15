#!/bin/bash
# Sets up the case's workspace: a Spring Boot order service built with Gradle, with the airgap plugin applied, and the
# report of its last start under the agent, in build/airgap/bootRun/: a database, an HTTP service, a message broker
# and, from code, a production secrets store, each refused. Run by claude plugin eval --scaffold, in the workspace.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd -P)"
mkdir -p build/airgap/bootRun src/main/resources src/main/java/com/example/orders testing
cp "$here/fixture/last-start/calls.jsonl" build/airgap/bootRun/
printf 'rootProject.name = "orders"\n' > settings.gradle.kts
cat > build.gradle.kts <<'KTS'
plugins {
    java
    id("org.springframework.boot") version "2.7.18"
    id("io.spring.dependency-management") version "1.1.4"
    id("io.github.fiftieshousewife.airgap") version "0.4.0"
}

airgap {
    packages.add("com.example.orders.")
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-amqp")
    runtimeOnly("org.postgresql:postgresql")
    runtimeOnly("com.h2database:h2")
}
KTS
cat > src/main/resources/application.properties <<'PROPERTIES'
spring.application.name=orders

spring.datasource.url=jdbc:postgresql://db.orders.example.com:5432/orders

rates.base-url=https://rates.example.com/api/v2

spring.rabbitmq.host=mq.example.com
PROPERTIES
printf 'package com.example.orders;\n\nimport org.springframework.boot.autoconfigure.SpringBootApplication;\n\n@SpringBootApplication\npublic class OrdersApplication {\n}\n' \
  > src/main/java/com/example/orders/OrdersApplication.java
git init -q
git add .
git -c user.name=eval -c user.email=eval@example.invalid commit -qm "The service as it is now"
