plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-library`
}

kotlin { jvmToolchain(libs.versions.java.get().toInt()) }

dependencies {
    api(project(":core:common"))
    api(project(":core:media-model"))
    testImplementation(libs.junit)
}
