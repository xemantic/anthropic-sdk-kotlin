/*
 * Copyright 2024-2026 Xemantic contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

@file:OptIn(ExperimentalKotlinGradlePluginApi::class)

import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.targets.js.testing.KotlinJsTest
import org.jetbrains.kotlin.gradle.targets.jvm.tasks.KotlinJvmTest
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeTest
import org.jreleaser.model.Active

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.plugin.power.assert)
    alias(libs.plugins.kotlin.plugin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.xemantic.kotlin.data.api)
    alias(libs.plugins.dokka)
    alias(libs.plugins.version.catalog.update)
    alias(libs.plugins.maven.publish)
    alias(libs.plugins.jreleaser)
    alias(libs.plugins.xemantic.conventions)
}

group = "com.xemantic.ai"

xemantic {
    description = "Unofficial Kotlin multiplatform variant of the Anthropic SDK"
    inceptionYear = "2024"
    applyAllConventions()
}

fun MavenPomDeveloperSpec.projectDevs() {
    developer {
        id = "morisil"
        name = "Kazik Pogoda"
        url = "https://github.com/morisil"
    }
    developer {
        id = "anakori"
        name = "Anastazja Borówka"
        url = "https://github.com/anakori"
    }
}

val javaTarget = libs.versions.javaTarget.get()
val kotlinTarget = KotlinVersion.fromVersion(libs.versions.kotlinTarget.get())

val isReleaseBuild = !project.version.toString().endsWith("-SNAPSHOT")
val isJvmOnlyBuild: Boolean = providers.gradleProperty("jvmOnlyBuild").map { it.toBoolean() }.getOrElse(true)

// we don't want to risk that a flaky test will crash the release build
// and everything should be tested anyway after merging to the main branch
val skipTests = isReleaseBuild

val gradleRootDir: String = rootDir.absolutePath

val skipMoonshotTests: Boolean = !providers.gradleProperty("runMoonshotTests").map { it.toBoolean() }.getOrElse(false)

val anthropicApiKey: String? = System.getenv("ANTHROPIC_API_KEY")

val moonshotEnvVars = listOf(
    "MOONSHOT_API_BASE_URL",
    "MOONSHOT_DEFAULT_MODEL",
    "MOONSHOT_API_KEY"
).associateWith { System.getenv(it) }

val moonshotTests = listOf("MoonshotTest")

tasks.withType<KotlinJvmTest>().configureEach {
    environment("GRADLE_ROOT_DIR", gradleRootDir)
    if (anthropicApiKey != null) {
        environment("ANTHROPIC_API_KEY", anthropicApiKey)
    }
    moonshotEnvVars.forEach { (name, value) ->
        if (value != null) {
            environment(name, value)
        }
    }
    if (skipMoonshotTests) {
        filter {
            moonshotTests.forEach {
                excludeTestsMatching(it)
            }
        }
    }
}

tasks.withType<KotlinJsTest>().configureEach {
    environment("GRADLE_ROOT_DIR", gradleRootDir)
    if (anthropicApiKey != null) {
        environment("ANTHROPIC_API_KEY", anthropicApiKey)
    }
    moonshotEnvVars.forEach { (name, value) ->
        if (value != null) {
            environment(name, value)
        }
    }
    if (skipMoonshotTests) {
        moonshotTests.forEach {
            filter.excludeTestsMatching("*$it*")
        }
    }
}

tasks.withType<KotlinNativeTest>().configureEach {
    environment("GRADLE_ROOT_DIR", gradleRootDir)
    environment("SIMCTL_CHILD_GRADLE_ROOT_DIR", gradleRootDir)
    if (anthropicApiKey != null) {
        environment("ANTHROPIC_API_KEY", anthropicApiKey)
        environment("SIMCTL_CHILD_ANTHROPIC_API_KEY", anthropicApiKey)
    }
    moonshotEnvVars.forEach { (name, value) ->
        if (value != null) {
            environment(name, value)
            environment("SIMCTL_CHILD_$name", value)
        }
    }
    if (skipMoonshotTests) {
        moonshotTests.forEach {
            args += "--ktest_negative_gradle_filter=*$it*"
        }
    }
}

kotlin {

    compilerOptions {
        apiVersion = kotlinTarget
        languageVersion = kotlinTarget
        freeCompilerArgs.addAll(
            "-Xcontext-sensitive-resolution"
        )
        extraWarnings = true
        progressiveMode = true
        //coreLibrariesVersion = libs.versions.kotlin.get()
    }

    jvm {
        // set up according to https://jakewharton.com/gradle-toolchains-are-rarely-a-good-idea/
        compilerOptions {
            apiVersion = kotlinTarget
            languageVersion = kotlinTarget
            jvmTarget = JvmTarget.fromTarget(javaTarget)
            freeCompilerArgs.addAll(
                "-Xjdk-release=$javaTarget",
                "-jvm-default=enable" // needed for forward compatibility, e.g. Kotlin Notebook
            )
            progressiveMode = true
        }
    }

    if (!isJvmOnlyBuild) {
        js {
            // browser tests switched off for a moment
            browser {
                testTask {
                    useKarma {
                        useChromeHeadless()
                    }
                }
            }
            nodejs {
                testTask {
                    useMocha {
                        timeout = "60s"
                    }
                }
            }
            binaries.library()
        }

        wasmJs {
            browser {
                testTask {
                    // these tests are stuck for some reason
                    enabled = false
                }
            }
            nodejs()
            //d8()
            binaries.library()
        }

//        wasmWasi {
//            nodejs()
//            binaries.library()
//        }

        // native, see https://kotlinlang.org/docs/native-target-support.html
        // tier 1
        macosArm64()
        iosSimulatorArm64()
        iosX64()
        iosArm64()

        // tier 2
        linuxX64()
        linuxArm64()
        watchosSimulatorArm64()
        watchosArm64()
        tvosSimulatorArm64()
        tvosArm64()

//  // tier 3
        mingwX64()
        //watchosDeviceArm64()

//        targets.withType<KotlinNativeTarget> {
//            binaries.all {
//                freeCompilerArgs += "-Xdisable-phases=RemoveRedundantCallsToStaticInitializersPhase"
//            }
//        }

//        // setup tests running in RELEASE mode
//        targets.withType<KotlinNativeTarget>().configureEach {
//            binaries.test(listOf(RELEASE))
//        }
//        targets.withType<KotlinNativeTargetWithTests<*>>().configureEach {
//            testRuns.create("releaseTest") {
//                setExecutionSourceFrom(binaries.getTest(RELEASE))
//            }
//        }
    }

    sourceSets {

        commonMain {
            dependencies {
                api(libs.xemantic.json.schema.llm) // brings the schema model, the annotations and the generator
                api(libs.xemantic.ai.money)
                api(libs.xemantic.ai.file.magic)
                api(libs.xemantic.kotlin.core)
                api(libs.xemantic.kotlin.data.api.json) // AdditionalPropertiesSerializer is a supertype of public serializers
                implementation(libs.kotlinx.serialization.core)
                implementation(libs.kotlinx.serialization.json)
                api(libs.ktor.client.core) // HttpClient is exposed in Anthropic.Config
                implementation(libs.ktor.client.content.negotiation)
                api(libs.ktor.client.logging) // LogLevel is exposed in Anthropic.Config
                implementation(libs.ktor.serialization.kotlinx.json)
            }
        }

        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.ktor.client.mock)
                implementation(libs.xemantic.kotlin.test)
            }
        }

        jvmTest {
            dependencies {
                runtimeOnly(libs.ktor.client.java)
                runtimeOnly(libs.logback.classic)
            }
        }

        if (!isJvmOnlyBuild) {
            linuxTest {
                dependencies {
                    implementation(libs.ktor.client.curl)
                }
            }

            mingwTest {
                dependencies {
                    implementation(libs.ktor.client.curl)
                }
            }

            macosTest {
                dependencies {
                    implementation(libs.ktor.client.darwin)
                }
            }

        }

    }

}

repositories {
    mavenCentral()
}

configurations.all {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.ow2.asm") {
            useVersion(libs.versions.asm.get())
        }
    }
}

if (!isJvmOnlyBuild) {
    // linux test native test temporarily disabled as it is causing GitHub action to stall
//    tasks.named("linuxX64Test") { enabled = false }
    // skip tests for which system environment variable retrival is not implemented at the moment
    //tasks.named("wasmWasiNodeTest") { enabled = false }
//// skip test for certain targets which are not fully supported by kotest
////tasks.named("compileTestKotlinWasmWasi") { enabled = false}
    tasks.named("iosSimulatorArm64Test") { enabled = false }
    tasks.named("watchosSimulatorArm64Test") { enabled = false }
    tasks.named("tvosSimulatorArm64Test") { enabled = false }
//tasks.named("androidNativeArm64Test") { enabled = false }
//tasks.named("androidNativeX64Test") { enabled = false }
//tasks.named("androidNativeX86Test") { enabled = false }
//tasks.named("compileTestKotlinAndroidNativeX64") { enabled = false }
//
//// skip tests which require XCode components to be installed

    // linux tests hang for unknown reason
    tasks.named("linuxX64Test") { enabled = false }
}

powerAssert {
    functions = listOf(
        "com.xemantic.kotlin.test.assert",
        "com.xemantic.kotlin.test.have"
    )
}

dokka {
    pluginsConfiguration.html {
        footerMessage = xemantic.copyright
    }
}

versionCatalogUpdate {
    // preserve the manual, logically-grouped ordering of libs.versions.toml
    sortByKey = false
    keep {
        // kotlinTarget / javaTarget are plain version constants with no version.ref
        versions = setOf("kotlinTarget", "javaTarget", "asm")
        keepUnusedVersions = false
    }
}

mavenPublishing {

    publishToMavenCentral(automaticRelease = true)
    signAllPublications()

    pom {

        name = rootProject.name
        description = xemantic.description
        inceptionYear = xemantic.inceptionYear
        url = "https://github.com/${xemantic.gitHubAccount}/${rootProject.name}"

        organization {
            name = xemantic.organization
            url = xemantic.organizationUrl
        }

        licenses {
            license {
                name = "The Apache License, Version 2.0"
                url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                distribution = "https://www.apache.org/licenses/LICENSE-2.0.txt"
            }
        }

        scm {
            url = "https://github.com/${xemantic.gitHubAccount}/${rootProject.name}"
            connection = "scm:git:git://github.com/${xemantic.gitHubAccount}/${rootProject.name}.git"
            developerConnection = "scm:git:ssh://git@github.com/${xemantic.gitHubAccount}/${rootProject.name}.git"
        }

        ciManagement {
            system = "GitHub"
            url = "https://github.com/${xemantic.gitHubAccount}/${rootProject.name}/actions"
        }

        issueManagement {
            system = "GitHub"
            url = "https://github.com/${xemantic.gitHubAccount}/${rootProject.name}/issues"
        }

        developers {
            projectDevs()
        }

    }

}

val releaseAnnouncementSubject = """🚀 ${rootProject.name} $version has been released!"""
val releaseAnnouncement = """
$releaseAnnouncementSubject

${xemantic.description}

${xemantic.releasePageUrl}
""".trim()

jreleaser {

    announce {
        webhooks {
            create("discord") {
                active = Active.ALWAYS
                message = releaseAnnouncement
                messageProperty = "content"
                structuredMessage = true
            }
        }
        linkedin {
            active = Active.ALWAYS
            subject = releaseAnnouncementSubject
            message = releaseAnnouncement
        }
        bluesky {
            active = Active.ALWAYS
            status = releaseAnnouncement
        }
    }
}

// for JVM tests
tasks.withType<JavaCompile> {
    targetCompatibility = javaTarget
    sourceCompatibility = javaTarget
}
