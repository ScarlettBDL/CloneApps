pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { google(); mavenCentral(); maven("https://jitpack.io") } }
rootProject.name = "CloneApps"
include(":app", ":Bcore", ":black-reflection", ":compiler")
// Motor de virtualización (NewBlackbox, Apache 2.0)
project(":Bcore").projectDir = file("engine/Bcore")
project(":black-reflection").projectDir = file("engine/black-reflection")
project(":compiler").projectDir = file("engine/compiler")
