import java.io.File
import java.net.URL
import java.security.MessageDigest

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
        versionCode = 3
        versionName = "1.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // Etapa A.5: minify + shrink de recursos ATIVADOS, com
            // regras em proguard-rules.pro (Retrofit/Gson/Room/Tink/
            // DataStore preservados). Assinatura DEBUG/TEMPORÁRIA
            // declarada: a chave definitiva é decisão do Victor e NÃO
            // é definida aqui. APK release assim serve para teste,
            // não é a assinatura final de distribuição.
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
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

// Tipografia Manrope (OFL 1.1): o arquivo variável (~165 KB) é
// baixado em tempo de build com SHA-256 fixo e embutido no APK
// como res/font/manrope.ttf — offline em runtime, sem dependência
// de download de fontes. O download em build existe porque o canal
// de escrita no repositório só aceita arquivos de texto UTF-8; a
// licença viaja no app em assets/licenses/manrope-OFL.txt.
val manropeResDir = layout.buildDirectory.dir("generated/neviFont/res")
val downloadManropeFont = tasks.register("downloadManropeFont") {
    outputs.dir(manropeResDir)
    doLast {
        val fontFile = manropeResDir.get().file("font/manrope.ttf").asFile
        val expectedSha256 =
            "3ae11c49db0455a3cc33e37d380f20fdb8c7f8b41dc07625c177e3d87a9d6ae6"
        fun sha256(file: File): String =
            MessageDigest.getInstance("SHA-256")
                .digest(file.readBytes())
                .joinToString("") { "%02x".format(it) }
        if (!fontFile.exists() || sha256(fontFile) != expectedSha256) {
            fontFile.parentFile.mkdirs()
            var lastError: Exception? = null
            for (attempt in 1..3) {
                try {
                    URL(
                        "https://github.com/google/fonts/raw/main/ofl/manrope/Manrope%5Bwght%5D.ttf"
                    ).openStream().use { input ->
                        fontFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    lastError = null
                    break
                } catch (e: Exception) {
                    lastError = e
                    if (attempt < 3) Thread.sleep(2000L * attempt)
                }
            }
            if (lastError != null) throw lastError
            check(sha256(fontFile) == expectedSha256) {
                "SHA-256 da fonte Manrope não confere; download abortado."
            }
        }
    }
}

android {
    sourceSets {
        getByName("main") {
            res.srcDir(manropeResDir)
        }
    }
}

tasks.named("preBuild") {
    dependsOn(downloadManropeFont)
}
