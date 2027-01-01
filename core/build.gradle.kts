import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins { kotlin("jvm") }

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies { testImplementation(kotlin("test-junit5")) }

tasks.test {
    useJUnitPlatform()
    systemProperty("java.awt.headless", "true")
    // -Pshots=<dir> makes ScreenTest write a PNG of every screen.
    providers.gradleProperty("shots").orNull?.let { systemProperty("shots", it) }
}
