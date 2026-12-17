plugins {
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.ktlint)
}
kotlin { jvmToolchain(25) }
dependencies {
    implementation(platform(libs.spring.boot.bom))
    implementation(project(":shared"))
    implementation(libs.spring.web)
    implementation(libs.jackson.kotlin)
    implementation(libs.coroutines)
    testImplementation(libs.spring.test) {
        exclude(group = "org.mockito")
    }
    testRuntimeOnly(libs.junit.launcher)
    implementation(libs.spring.jdbc)
    implementation(libs.spring.validation)
    implementation(libs.liquibase)
    implementation(libs.springdoc)
    implementation(libs.spring.security)
    implementation(libs.spring.kafka)
    runtimeOnly(libs.postgresql)
    testImplementation(libs.testcontainers.postgresql)
    testImplementation(libs.spring.security.test)
}
tasks.test { useJUnitPlatform { excludeTags("external", "system") } }
tasks.bootJar { archiveFileName.set("app.jar") }

tasks.register<Test>("externalTest") {
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("external") }
    outputs.upToDateWhen { false }
}
tasks.register<Test>("systemTest") {
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("system") }
    outputs.upToDateWhen { false }
}
