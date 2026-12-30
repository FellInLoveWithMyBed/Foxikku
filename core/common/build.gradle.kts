plugins {
    id("mihon.library")
    kotlin("plugin.serialization")
}

android {
    namespace = "eu.kanade.tachiyomi.core.common"
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=kotlinx.serialization.ExperimentalSerializationApi",
        )
    }
}

dependencies {
    implementation(projects.i18n)

    api(libs.logcat)

    api(libs.rxjava)

    api(libs.okhttp.core)
    api(libs.okhttp.logging)
    api(libs.okhttp.brotli)
    api(libs.okhttp.dnsoverhttps)
    api(libs.okio)

    implementation(libs.image.decoder)

    implementation(libs.unifile)
    implementation(libs.libarchive)

    api(kotlinx.coroutines.core)
    api(kotlinx.serialization.json)
    api(kotlinx.serialization.json.okio)

    api(libs.preferencektx)

    // FOX --> WebView client hints for WebViewUtil.setUserAgent
    implementation(androidx.webkit)
    // FOX <--

    implementation(libs.jsoup)

    // Sort
    implementation(libs.natural.comparator)

    // JavaScript engine
    implementation(libs.bundles.js.engine)

    // FOX --> FFmpeg-kitNext 9.1.0 built locally against FFmpeg n9.1
    // flatDir module dependency: a direct files(...) .aar is rejected when building an AAR
    implementation(mapOf("name" to "ffmpeg-kit-next-9.1.0", "ext" to "aar"))
    // FOX <--

    // TorrServer
    implementation(aniyomilibs.torrserver)

    // Tests
    testImplementation(libs.bundles.test)
}
