pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral() } }
rootProject.name = "FatiPain"
include(":app", ":drawing-engine", ":canvas-renderer", ":ui-components")
