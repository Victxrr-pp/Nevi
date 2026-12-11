plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.nevi.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.nevi.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // P16: minify NÃO ativado nesta campanha — o CI atual só
            // comprova assembleDebug e ativar sem build release
            // testado arriscaria quebrar Retrofit/Gson/Room/Tink em
            // produção. Limitação documentada no README.
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    buildFeatures {
        compose = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    // Cofre de chaves: DataStore Preferences 1.1.1 + Tink 1.24.0
    // (AES-256-GCM, chave mestra no Android Keystore).
    // DataStore/datastore-tink 1.3.0 exige metadata Kotlin 2.2.0 e
    // quebra com o compilador Kotlin 2.0.0 (CI run #86). Para preservar
    // a toolchain estável (Kotlin/KSP/AGP/Gradle/Compose/Room), o
    // AeadSerializer é implementado no próprio app (NeviAeadSerializer)
    // sobre o DataStore 1.1.1. security-crypto NÃO foi usado (depreciado).
    implementation(libs.datastore.preferences)
    implementation(libs.tink.android)
    ksp(libs.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // HTTP simulado (MockWebServer) e SQLite real em JVM para os
    // testes de cliente/migração — nenhum provedor real é chamado.
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.sqlite.jdbc)

    androidTestImplementation(libs.androidx.test.ext.junit)
    // AndroidJUnitRunner (testInstrumentationRunner) vive neste artefato.
    // Sem ele o APK de teste compila (a classe só aparece como string),
    // mas a instrumentação crasha ao instanciar o runner: foi a causa
    // do "Process crashed" nos dois testes do run Demonstracao #1.
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.room.testing)
    // Demonstração prática no emulador (DemoNeviInstrumentedTest):
    // dirige a UI real e captura screenshots. Só teste, sem produção.
    androidTestImplementation(libs.androidx.test.uiautomator)
}
