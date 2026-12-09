plugins {
    alias(libs.plugins.shadow) apply false
    id("io.github.fiftieshousewife.java-conventions") apply false
    id("io.github.fiftieshousewife.airgap-publishing") apply false
    id("io.github.fiftieshousewife.airgap-central-portal")
}

subprojects {
    apply(plugin = "io.github.fiftieshousewife.airgap-build")
}
