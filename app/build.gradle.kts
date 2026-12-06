import java.util.Properties
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.gradle.testing.jacoco.tasks.JacocoReport

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    jacoco
}

// La URL de la API sale de la propiedad Gradle smartvoltApiUrl. En debug el valor
// por defecto apunta al emulador (10.0.2.2 es el PC visto desde el emulador).
// Para un teléfono físico se pasa -PsmartvoltApiUrl=http://IP_DEL_PC:8080/ y para
// release se usa HTTPS (por defecto la URL de Render/Railway del despliegue).
val apiUrlDebug = providers.gradleProperty("smartvoltApiUrl")
    .getOrElse("http://10.0.2.2:8080/")
    .let { if (it.endsWith("/")) it else "$it/" }
val apiUrlRelease = providers.gradleProperty("smartvoltApiUrl")
    .getOrElse("https://smartvolt-api-joaquin.onrender.com/")
    .let { if (it.endsWith("/")) it else "$it/" }

// La firma de release es opcional en compilación: si existe keystore.properties en
// la raíz del proyecto se firma el APK; si no existe, el build sigue funcionando.
// Ese archivo y el .jks están excluidos de Git por .gitignore.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "cl.smartvolt.asistencia"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "cl.smartvolt.asistencia"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // URL por defecto para debug: emulador Android contra el backend local.
        buildConfigField("String", "API_BASE_URL", "\"$apiUrlDebug\"")
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // HTTP local permitido solo en debug (ver app/src/debug/AndroidManifest.xml).
        }
        release {
            optimization {
                enable = false
            }
            // Release usa HTTPS salvo que se pase una URL explícita con -PsmartvoltApiUrl.
            buildConfigField("String", "API_BASE_URL", "\"$apiUrlRelease\"")
            if (keystorePropertiesFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        // minSdk 24: java.time se usa en el dominio y necesita desugaring para
        // funcionar también en Android 7.0/7.1 (API 24-25).
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            // Robolectric necesita los recursos de Android para las pruebas Compose.
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging.interceptor)

    // Persistencia local: Room guarda una copia de faena, marcas, solicitudes
    // y usuarios para poder seguir mostrando datos si el servidor no responde.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // WorkManager envía las marcas y solicitudes pendientes cuando hay red.
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    coreLibraryDesugaring(libs.desugar.jdk.libs)
}

// Las pruebas unitarias corren con JDK 17 para que MockK y Robolectric funcionen
// igual aunque el daemon de Gradle use una versión más nueva.
tasks.withType<Test>().configureEach {
    javaLauncher.set(
        javaToolchains.launcherFor {
            languageVersion.set(JavaLanguageVersion.of(17))
        }
    )
    jvmArgs("-Dnet.bytebuddy.experimental=true")
    extensions.configure<JacocoTaskExtension> {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.internal.*")
    }
}

jacoco {
    toolVersion = "0.8.13"
}

// Reporte HTML/XML de cobertura de las pruebas unitarias de debug.
// Se excluyen clases generadas por Android y las pantallas Compose para que el
// porcentaje refleje la lógica de modelos, utilidades, ViewModels y datos.
tasks.register<JacocoReport>("jacocoTestReport") {
    dependsOn("testDebugUnitTest")
    group = "verification"
    description = "Genera el reporte de cobertura de las pruebas unitarias de debug."

    reports {
        xml.required.set(true)
        html.required.set(true)
    }

    // Solo se mide la lógica: ViewModels, datos, modelos y utilidades. La UI
    // Compose, la Activity, el NavHost y las clases generadas quedan fuera.
    val incluir = listOf(
        "cl/smartvolt/asistencia/viewmodel/**",
        "cl/smartvolt/asistencia/datos/**",
        "cl/smartvolt/asistencia/modelo/**",
        "cl/smartvolt/asistencia/util/**"
    )
    val filtros = listOf(
        "**/R.class",
        "**/R$*.class",
        "**/BuildConfig.*",
        "**/Manifest*.*",
        "**/*Test*.*",
        "**/MainActivity.*",
        "**/AppNavHost*.*",
        "android/**/*.*",
        "**/databinding/**",
        "**/ui/**",
        "**/*Composable*.*",
        "**/*_Factory.*",
        "**/*_Impl*.*",
        "**/*Dao_Impl*.*",
        "**/AppDatabase_Impl*.*",
        "**/*JsonAdapter.*",
        "**/RoomDatabase*.*",
        // PdfDocument usa gráficos nativos de Android y no se ejecuta en la JVM.
        "**/ReportePdf*.*"
    )

    classDirectories.setFrom(
        files(
            // AGP 9 compila Kotlin con el compilador incorporado y deja las clases acá.
            fileTree(
                layout.buildDirectory.dir(
                    "intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"
                )
            ) {
                include(incluir)
                exclude(filtros)
            },
            fileTree(
                layout.buildDirectory.dir("intermediates/javac/debug/compileDebugJavaWithJavac/classes")
            ) {
                include(incluir)
                exclude(filtros)
            }
        )
    )
    sourceDirectories.setFrom(files("src/main/java"))
    executionData.setFrom(
        fileTree(layout.buildDirectory) {
            include("jacoco/testDebugUnitTest.exec")
        }
    )
}
