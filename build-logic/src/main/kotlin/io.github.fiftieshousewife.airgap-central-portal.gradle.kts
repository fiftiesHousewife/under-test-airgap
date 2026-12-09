apply(plugin = "com.gradleup.nmcp.aggregation")

configure<nmcp.NmcpAggregationExtension> {
    centralPortal {
        username = providers.gradleProperty("centralPortalUsername")
        password = providers.gradleProperty("centralPortalPassword")
        publishingType = "AUTOMATIC"
    }
}

dependencies {
    listOf(":agent", ":junit", ":stand-ins", ":maven-extension", ":maven-plugin", ":gradle-plugin")
        .forEach { "nmcpAggregation"(project(it)) }
}
