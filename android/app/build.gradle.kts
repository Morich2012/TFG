plugins {
    id("com.android.application")
}

/** Propiedad de Gradle (-P o gradle.properties) o, si no está, variable de entorno. */
fun valor(nombre: String): String? =
    (project.findProperty(nombre) as String?) ?: System.getenv(nombre)

android {
    namespace = "es.upm.tfg.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "es.upm.tfg.app"
        minSdk = 26          // RNF-13: Android 8.0 o superior
        targetSdk = 36
        // La CI pasa el número de ejecución para que cada APK nuevo se instale encima del anterior.
        versionCode = valor("VERSION_CODE")?.toInt() ?: 1
        versionName = "0.9.0"
        // 10.0.2.2 es el ordenador desde el emulador de Android. En un móvil real, la IP del
        // ordenador en la red local: ./gradlew installDebug -PapiUrl=http://192.168.1.20:8080/api/v1/
        val apiUrl = (project.findProperty("apiUrl") as String?) ?: "http://10.0.2.2:8080/api/v1/"
        buildConfigField("String", "API_URL", "\"$apiUrl\"")
    }

    // Firma del APK que se reparte a las familias. La clave NUNCA está en el repo: se lee de
    // variables de entorno (la CI, desde los secretos de GitHub) o de ~/.gradle/gradle.properties
    // en el PC. Sin ellas, assembleRelease genera un APK sin firmar (no instalable).
    signingConfigs {
        create("familias") {
            val archivo = valor("FIRMA_ARCHIVO")
            if (archivo != null) {
                storeFile = file(archivo)
                storePassword = valor("FIRMA_CONTRASENA")
                keyAlias = valor("FIRMA_ALIAS")
                keyPassword = valor("FIRMA_CONTRASENA_CLAVE") ?: valor("FIRMA_CONTRASENA")
            }
        }
    }

    buildTypes {
        release {
            // Sin R8: Retrofit y Gson necesitarían reglas de ofuscación y el APK es solo para el piloto.
            isMinifyEnabled = false
            if (valor("FIRMA_ARCHIVO") != null) {
                signingConfig = signingConfigs.getByName("familias")
            }
        }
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
    // Avisos sin servicios de terceros: la app pregunta al backend cada 15 minutos.
    implementation("androidx.work:work-runtime:2.12.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
