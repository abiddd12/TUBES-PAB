plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.ruangboga.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.ruangboga.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Alamat API Flask di laptop.
        // HP asli (satu WiFi dengan laptop): IP laptop dari "Running on http://192.168.x.x:5000"
        // Emulator Android Studio: ganti menjadi "http://10.0.2.2:5000/"
        buildConfigField("String", "BASE_URL", "\"http://192.168.1.13:5000/\"")
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)

    // MVVM
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    // REST API
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging)
    // Foto menu
    implementation(libs.coil)
    // Tarik untuk muat ulang
    implementation(libs.androidx.swiperefreshlayout)
    // Pengecekan status pesanan di latar belakang (notifikasi)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
