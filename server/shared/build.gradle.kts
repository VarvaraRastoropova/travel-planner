plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.spring)
    alias(libs.plugins.ktlint)
}
kotlin { jvmToolchain(25) }

dependencies {
    implementation(platform(libs.spring.boot.bom))
    implementation(platform(libs.grpc.bom))
    implementation(libs.spring.web)
    implementation(libs.jackson.kotlin)
    implementation(libs.coroutines)
    api(libs.grpc.kotlin)
    api(libs.grpc.netty)
    api(project(":contracts"))
    testImplementation(libs.spring.test) {
        exclude(group = "org.mockito")
    }
    testRuntimeOnly(libs.junit.launcher)
}
tasks.test { useJUnitPlatform() }
