plugins { kotlin("jvm") version "2.4.21" }
repositories { mavenCentral() }
dependencies {
    implementation("io.ktor:ktor-server-core:3.6.2")
    implementation("io.insert-koin:koin-ktor:4.2.2")
    testImplementation(kotlin("test"))
    testImplementation("io.ktor:ktor-server-test-host:3.6.2")
    testImplementation("io.insert-koin:koin-test:4.2.2")
}
tasks.test { useJUnitPlatform(); testLogging { events("passed", "failed"); exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.SHORT } }
