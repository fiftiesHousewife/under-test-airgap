apply(plugin = "com.gradleup.nmcp.aggregation")

configure<nmcp.NmcpAggregationExtension> {
    centralPortal {
        username = providers.gradleProperty("centralPortalUsername")
        password = providers.gradleProperty("centralPortalPassword")
        publishingType = "AUTOMATIC"
    }
}

dependencies {
    listOf(":airgap-agent", ":airgap-junit", ":airgap-h2", ":airgap-mail-stand-in", ":airgap-maven-extension", ":airgap-maven-plugin", ":airgap-gradle-plugin")
        .forEach { "nmcpAggregation"(project(it)) }
}
