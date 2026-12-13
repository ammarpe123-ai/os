plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-library`
}

kotlin { jvmToolchain(libs.versions.java.get().toInt()) }

dependencies { testImplementation(libs.junit) }
