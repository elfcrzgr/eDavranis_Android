plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.elfcrzgr.e_davranis"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.elfcrzgr.e_davranis"
        minSdk = 24
        targetSdk = 36
        versionCode = 13
        versionName = "1.13"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)

    implementation("com.github.bumptech.glide:glide:4.16.0")

    // FIREBASE
    implementation(platform("com.google.firebase:firebase-bom:33.1.0"))
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-storage")
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-config:21.4.1")
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-messaging")

    implementation("com.google.android.play:app-update:2.1.0")

    // AdMob TAMAMEN KALDIRILDI
    // implementation("com.google.android.gms:play-services-ads:23.0.0")

    // LevelPlay (ironSource) Mediation SDK
    implementation("com.unity3d.ads-mediation:mediation-sdk:9.2.0")

    // --- Panelde aktif olan network adapter'ları ---
    implementation("com.unity3d.ads-mediation:unityads-adapter:5.3.0")
    implementation("com.unity3d.ads:unity-ads:4.16.4")

    implementation("com.unity3d.ads-mediation:chartboost-adapter:4.3.22")
    implementation("com.chartboost:chartboost-sdk:9.9.2")

    implementation("com.unity3d.ads-mediation:facebook-adapter:4.3.50")
    implementation("com.facebook.android:audience-network-sdk:6.20.0")

    implementation("com.startapp:unity-ads-mediation:2.0.4") {
        exclude(group = "com.startapp", module = "inapp-sdk")
    }
    implementation("com.startapp:inapp-sdk:5.2.6")

    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)
}