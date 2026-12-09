plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.gradle.nmcp.plugin)
    implementation(libs.gradle.cyclonedx.plugin)
}

gradlePlugin {
    plugins {
        register("airgapBuild") {
            id = "io.github.fiftieshousewife.airgap-build"
            implementationClass = "io.github.fiftieshousewife.airgap.build.AirgapBuildPlugin"
        }
    }
}
