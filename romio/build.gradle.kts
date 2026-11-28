plugins {
    id("java-test-fixtures")
}

dependencies {
    implementation(project(":utils"))
}

tasks.named<Test>("test") {
    filter {
        excludeTestsMatching("*RomHandler*Test")
    }
}

tasks.register<Test>("testROMs") {
    description = "Runs tests dependent on loading ROM files."
    group = "verification"

    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    systemProperty("romsPath", (project.findProperty("romsPath") as String?) ?: rootProject.file("roms").absolutePath)

    shouldRunAfter("test")

    useJUnitPlatform()
    ignoreFailures = true
    // yao 15/10/2026: -PromTestHeap=7G for the 3DS move data tests
    maxHeapSize = (project.findProperty("romTestHeap") as String?) ?: "4G"

    filter {
        includeTestsMatching("*RomHandler*Test")
    }
}