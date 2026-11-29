plugins {
    id("com.android.application")
}

android {
    namespace = "es.upm.tfg.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "es.upm.tfg.app"
        minSdk = 26          // RNF-13: Android 8.0 o superior
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        // 10.0.2.2 es el ordenador desde el emulador de Android. En un móvil real, la IP del
        // ordenador en la red local: ./gradlew installDebug -PapiUrl=http://192.168.1.20:8080/api/v1/
        val apiUrl = (project.findProperty("apiUrl") as String?) ?: "http://10.0.2.2:8080/api/v1/"
        buildConfigField("String", "API_URL", "\"$apiUrl\"")
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.8.7")
    implementation("androidx.lifecycle:lifecycle-livedata:2.8.7")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
