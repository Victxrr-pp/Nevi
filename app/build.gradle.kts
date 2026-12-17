import java.security.MessageDigest
import java.util.Base64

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

    // Assinatura fixa de release (autorizada por Victor em 2026-12-16):
    // a chave vive FORA do repo, em GitHub Actions secrets
    // (NEVI_KEYSTORE_BASE64 decodificado para NEVI_KEYSTORE_PATH no
    // runner, NEVI_KEYSTORE_PASSWORD, NEVI_KEY_ALIAS, NEVI_KEY_PASSWORD).
    // Sem os secrets (build local), cai para a assinatura debug com
    // aviso — esse APK volta a conflitar na instalação por cima.
    val neviKeystorePath = System.getenv("NEVI_KEYSTORE_PATH")
    val hasFixedSigning = !neviKeystorePath.isNullOrBlank() &&
        !System.getenv("NEVI_KEYSTORE_PASSWORD").isNullOrBlank()
    signingConfigs {
        create("release") {
            if (hasFixedSigning) {
                storeFile = file(neviKeystorePath!!)
                storePassword = System.getenv("NEVI_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NEVI_KEY_ALIAS") ?: "nevi"
                keyPassword = System.getenv("NEVI_KEY_PASSWORD")
                    ?: System.getenv("NEVI_KEYSTORE_PASSWORD")
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        release {
            // Minify + shrink de recursos ATIVADOS, regras em
            // proguard-rules.pro. Assinatura: chave fixa via secrets
            // quando presentes; senão debug temporária (fallback local).
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasFixedSigning) {
                signingConfigs.getByName("release")
            } else {
                logger.warn(
                    "NEVI: secrets de assinatura ausentes; release assinado " +
                        "com chave DEBUG temporária (conflita ao instalar por cima)."
                )
                signingConfigs.getByName("debug")
            }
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

// Tipografia Manrope (OFL 1.1): arquivo variável (~165 KB) embutido
// no APK como res/font/manrope.ttf. A fonte também vive no repo em
// base64 (app/src/main/font/manrope.ttf.b64.part1..4); a tarefa
// decodifica localmente com SHA-256 conferido — sem download.
// Licença em assets/licenses/manrope-OFL.txt.
val manropeResDir = layout.buildDirectory.dir("generated/neviFont/res")
val downloadManropeFont = tasks.register("downloadManropeFont") {
    outputs.dir(manropeResDir)
    doLast {
        val fontFile = manropeResDir.get().file("font/manrope.ttf").asFile
        val expectedSha256 =
            "3ae11c49db0455a3cc33e37d380f20fdb8c7f8b41dc07625c177e3d87a9d6ae6"
        fontFile.parentFile.mkdirs()
        val encoded = (1..4).joinToString("") { part ->
            layout.projectDirectory
                .file("src/main/font/manrope.ttf.b64.part$part")
                .asFile.readText()
        }
        val decoded = Base64.getMimeDecoder().decode(encoded)
        fontFile.writeBytes(decoded)
        val actualSha256 = MessageDigest.getInstance("SHA-256")
            .digest(decoded)
            .joinToString("") { "%02x".format(it) }
        check(actualSha256 == expectedSha256) {
            "SHA-256 da fonte Manrope não confere; build abortado."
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
