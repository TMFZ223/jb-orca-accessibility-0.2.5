plugins {
    id("java")
    id("org.jetbrains.intellij.platform") version "2.18.1"
}

group = "org.jborca"
version = "0.2.5"

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
}

dependencies {
    intellijPlatform {
        intellijIdea("2026.2.1")
        testFramework(org.jetbrains.intellij.platform.gradle.TestFrameworkType.Platform)
    }
}

intellijPlatform {
    pluginConfiguration {
        version = project.version.toString()
        ideaVersion {
            sinceBuild = "262"
        }
    }
}

tasks {
    withType<JavaCompile> {
        options.release.set(25)
        options.encoding = "UTF-8"
    }
}
