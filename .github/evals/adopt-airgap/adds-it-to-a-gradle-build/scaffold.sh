#!/bin/bash
# Sets up the case's workspace: a small Spring Boot order service built with Gradle 7.6, whose code is in
# com.example.orders and its subpackages, with a production profile named prd and Mockito's inline mock maker. Run by
# claude plugin eval --scaffold, in the workspace.
set -euo pipefail
mkdir -p gradle/wrapper src/main/resources src/test/java/com/example/orders
for package in orders orders/web orders/store orders/mail; do mkdir -p "src/main/java/com/example/$package"; done
printf 'distributionUrl=https\\://services.gradle.org/distributions/gradle-7.6.4-bin.zip\n' \
  > gradle/wrapper/gradle-wrapper.properties
printf 'rootProject.name = "orders"\n' > settings.gradle.kts
cat > build.gradle.kts <<'KTS'
plugins {
    java
    id("org.springframework.boot") version "2.7.18"
    id("io.spring.dependency-management") version "1.1.4"
}

group = "com.example"

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    runtimeOnly("org.postgresql:postgresql")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.mockito:mockito-inline:4.11.0")
}

tasks.test {
    useJUnitPlatform()
}
KTS
class() { printf 'package %s;\n\npublic class %s {\n}\n' "$1" "$2" > "src/main/java/$(echo "$1" | tr . /)/$2.java"; }
class com.example.orders OrdersApplication
class com.example.orders.web OrderController
class com.example.orders.web OrderView
class com.example.orders.store OrderRepository
class com.example.orders.store LedgerStore
class com.example.orders.mail ReceiptMailer
printf 'package com.example.orders;\n\nclass OrdersApplicationTest {\n}\n' > src/test/java/com/example/orders/OrdersApplicationTest.java
printf 'spring.datasource.url=jdbc:postgresql://localhost:5432/orders\n' > src/main/resources/application.properties
printf 'spring.datasource.url=jdbc:postgresql://db-orders.prd.example.net:5432/orders\n' \
  > src/main/resources/application-prd.properties
git init -q
git add .
git -c user.name=eval -c user.email=eval@example.invalid commit -qm "The service as it is now"
