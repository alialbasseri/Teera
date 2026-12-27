plugins {
    kotlin("jvm") version "2.0.21" apply false
    kotlin("multiplatform") version "2.0.21" apply false
    kotlin("plugin.serialization") version "2.0.21" apply false
    id("com.android.application") version "8.13.0" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}

/*
 * Which room server an app build talks to. The live server runs the live branch's code and
 * teera-test runs teera-2.0-staging's. A test build on the live server sends messages the
 * older code cannot read (the "Could not read that message" of December 2026), and its
 * players never meet the ones testing on the web page of teera-test. So a build made from
 * the live branch talks to the live server, and every other build to teera-test.
 * -Pteera.server=wss://... still points any build anywhere. Android store builds (release)
 * always go to the live server unless told otherwise; see app/build.gradle.kts.
 */
val teeraLiveServer = "wss://teera.techvisi0n.com/ws"
val teeraTestServer = "wss://teera-test.onrender.com/ws"
val teeraLiveBranch = "claude/android-domino-multiplayer-0drvhg"
val teeraBranch: String = System.getenv("GITHUB_REF_NAME")?.takeIf { it.isNotBlank() }
    ?: runCatching {
        ProcessBuilder("git", "rev-parse", "--abbrev-ref", "HEAD").directory(rootDir).redirectErrorStream(true)
            .start().inputStream.bufferedReader().readText().trim()
    }.getOrDefault("")
extra["teeraLiveServer"] = teeraLiveServer
extra["teeraAppServer"] = (findProperty("teera.server") as String?)
    ?: if (teeraBranch == teeraLiveBranch) teeraLiveServer else teeraTestServer
