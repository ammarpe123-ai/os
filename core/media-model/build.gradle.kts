plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-library`
}

kotlin { jvmToolchain(libs.versions.java.get().toInt()) }

dependencies {
    api(project(":core:common"))
    testImplementation(libs.junit)
}
