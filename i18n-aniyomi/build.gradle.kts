import mihon.buildlogic.generatedBuildDir
import mihon.buildlogic.tasks.getLocalesConfigTask
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

plugins {
    id("com.android.kotlin.multiplatform.library")
    kotlin("multiplatform")
    alias(libs.plugins.moko)
}

kotlin {
    android {
        namespace = "tachiyomi.i18n.aniyomi"
        compileSdk = 37
        minSdk = 26

        // FOX --> Android resources are opt-in with the AGP 9 KMP library plugin.
        androidResources.enable = true
        // FOX <--
    }

    applyDefaultHierarchyTemplate()

    sourceSets {
        commonMain {
            dependencies {
                api(libs.moko.core)
            }
        }
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
}

val generatedAndroidResourceDir = generatedBuildDir.resolve("android/res")

// FOX --> keep the moko resource folders and the generated locale config in the Android resources.
androidComponents {
    onVariants { variant ->
        variant.sources.res?.addStaticSourceDirectory("src/commonMain/resources")
        variant.sources.res?.addStaticSourceDirectory(generatedAndroidResourceDir.absolutePath)
    }
}
// FOX <--

multiplatformResources {
    resourcesClassName.set("AYMR")
    resourcesPackage.set("tachiyomi.i18n.aniyomi")
}

tasks {
    val localesConfigTask = project.getLocalesConfigTask(generatedAndroidResourceDir)
    matching { it.name == "preBuild" || it.name.contains("Resource") }.configureEach {
        dependsOn(localesConfigTask)
    }
}
