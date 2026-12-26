import java.util.Properties
import java.time.LocalDate
import java.time.ZoneId

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

/**
 * The app's main icon (item 21, Ali's pick 2). Game centers such as Realme's Game Space draw the
 * app's main icon, which no app can change once installed; only an update can. So a build made
 * in the winter season carries the winter Teera as its main icon, and a build made after it the
 * usual one. The home screen still switches by itself (PhoneExtras.kt SeasonIcon).
 * -Pteera.mainIcon=winter or =default overrides the date.
 */
fun mainIconIsWinter(): Boolean {
    when (project.findProperty("teera.mainIcon")?.toString()) {
        "winter" -> return true
        "default" -> return false
    }
    // Built from 15 December to 10 January (Baghdad): in players' hands by the season
    // (20 December to 20 January), after a few days in the stores' review.
    val today = LocalDate.now(ZoneId.of("Asia/Baghdad"))
    return (today.monthValue == 12 && today.dayOfMonth >= 15) || (today.monthValue == 1 && today.dayOfMonth <= 10)
}
val MAIN_ICON_WINTER = mainIconIsWinter()

/** Google's test AdMob app, and Ali's real one (the same as core RealAds.ANDROID_APP; AdsIdsTest checks). */
val ADMOB_TEST_APP = "ca-app-pub-3940256099942544~3347511713"
val ADMOB_REAL_APP = "ca-app-pub-8409808508228842~9043856588"

android {
    namespace = "com.teera.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.teera.app"
        // 26: the room server a phone runs to host on the Wi-Fi needs java.time and NIO.
        minSdk = 26
        targetSdk = 36
        versionCode = 35
        versionName = "3.0"

        // The room server: teera-test for a build from any branch but the live one (the
        // root build.gradle.kts says why); -Pteera.server=... points a build elsewhere.
        // AdMob's app id is read from the manifest, so it cannot come from the server: Google's
        // test app in debug builds (teera-test, the download page); the store build (release,
        // below) carries the real one by itself. -Pteera.admobApp=... overrides either.
        manifestPlaceholders["admobAppId"] = project.findProperty("teera.admobApp") ?: ADMOB_TEST_APP
        manifestPlaceholders["appIcon"] = if (MAIN_ICON_WINTER) "@mipmap/ic_launcher_winter" else "@mipmap/ic_launcher"
        manifestPlaceholders["appRoundIcon"] = if (MAIN_ICON_WINTER) "@mipmap/ic_launcher_winter" else "@mipmap/ic_launcher_round"
        buildConfigField(
            "String", "SERVER_URL",
            "\"${rootProject.extra["teeraAppServer"]}\"",
        )
    }

    // The key every build so far has been signed with, kept with the code: Android only
    // installs an update over an app signed with the same key, so a build from a fresh
    // machine must not mint a new one. A debug key, password "android"; publishing on
    // Google Play will use a separate release key.
    signingConfigs {
        getByName("debug") {
            storeFile = file("signing/teera-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // The Google Play upload key. Kept off the repo: keystore.properties (gitignored)
        // names the keystore file and its passwords; a machine without it builds an
        // unsigned release, which Play refuses, rather than one signed with the wrong key.
        val releaseProps = rootProject.file("keystore.properties")
        if (releaseProps.exists()) {
            val p = Properties().apply { releaseProps.inputStream().use(::load) }
            create("release") {
                storeFile = file(p.getProperty("storeFile"))
                storePassword = p.getProperty("storePassword")
                keyAlias = p.getProperty("keyAlias")
                keyPassword = p.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // What goes to the stores plays on the live server, whichever branch built it.
            buildConfigField(
                "String", "SERVER_URL",
                "\"${project.findProperty("teera.server") ?: rootProject.extra["teeraLiveServer"]}\"",
            )
            // The store build: Ali's real AdMob app (core RealAds.ANDROID_APP). The ad units stay
            // Google's test ones until the admin page's ads tab gets the real ones at release.
            manifestPlaceholders["admobAppId"] = project.findProperty("teera.admobApp") ?: ADMOB_REAL_APP
            signingConfigs.findByName("release")?.let { signingConfig = it }
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Lets the Compose screens be rendered and tapped in a plain JVM test, so an
    // interaction bug is caught here rather than on somebody's phone.
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
            // Screen tests must not reach the real internet server through the app's
            // always-on connection (friends, invitations).
            all { it.systemProperty("teera.noPresence", "true") }
        }
    }

    sourceSets["main"].java.srcDirs("src/main/kotlin")
    sourceSets["test"].java.srcDirs("src/test/kotlin")

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "/META-INF/INDEX.LIST",
            "/META-INF/io.netty.versions.properties",
            "/META-INF/DEPENDENCIES",
        )
    }
}

// Robolectric fetches its Android runtime itself, which a sandboxed build cannot always
// reach. Point it at a jar that is already on disk when one has been put there.
tasks.withType<Test>().configureEach {
    val offline = File(System.getProperty("user.home"), "robolectric-deps")
    if (offline.isDirectory) {
        systemProperty("robolectric.offline", "true")
        systemProperty("robolectric.dependency.dir", offline.absolutePath)
    }
}

dependencies {
    implementation(project(":core"))
    // The same room server the cloud runs, so a phone can host a table on the Wi-Fi.
    implementation(project(":room"))
    implementation("io.ktor:ktor-server-cio-jvm:2.3.12")

    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation("androidx.core:core-ktx:1.13.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Notifications when the app is closed (invitations, your turn). Set up by hand from
    // the project's values in Push.kt rather than the google-services plugin.
    implementation("com.google.firebase:firebase-messaging:24.1.0")
    // Signing in with Google (Credential Manager) and with Facebook; the server checks both.
    implementation("androidx.credentials:credentials:1.3.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
    implementation("com.facebook.android:facebook-login:17.0.0")
    // Ads (off until the developer switches them on), Google's consent form, the store, the rating window.
    implementation("com.google.android.gms:play-services-ads:23.6.0")
    implementation("com.google.android.ump:user-messaging-platform:3.1.0")
    implementation("com.android.billingclient:billing-ktx:7.1.1")
    implementation("com.google.android.play:review-ktx:2.0.2")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
}
