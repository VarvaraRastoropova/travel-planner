rootProject.name = "travel-planner"
include("shared", "contracts", "travel-service", "recommendation-service", "location-service")
dependencyResolutionManagement {
    repositories { mavenCentral() }
}
