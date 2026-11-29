// AGP 9 compila Kotlin por sí mismo; el complemento de Compose tiene que ir con la misma versión de Kotlin.
plugins {
    id("com.android.application") version "9.4.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
}
