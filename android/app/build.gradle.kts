plugins {
    id("com.android.application") version "8.11.1"
    id("org.jetbrains.kotlin.android") version "2.2.21"
}

android {
    namespace = "io.github.nuccig.hilohelper"
    compileSdk = 35
    defaultConfig {
        applicationId = "io.github.nuccig.hilohelper"
        minSdk = 30
        targetSdk = 35
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }          // celular de 64 bits e emulador
    }
    androidResources { noCompress += "onnx" }
    // Modelos e golden vêm de `python -m android.preparar`; as referências são as mesmas do app do PC.
    sourceSets {
        getByName("main").assets.srcDirs("../gerado/app", "../../hol/referencias")
        getByName("androidTest").assets.srcDirs("../gerado/teste")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { jvmToolchain(17) }

val conferirGerado = tasks.register("conferirGerado") {
    val manifesto = rootDir.resolve("gerado/teste/ouro/manifesto.json")
    doLast {
        if (!manifesto.isFile) throw GradleException("android/gerado is missing: run python -m android.preparar")
    }
}
tasks.named("preBuild") { dependsOn(conferirGerado) }

dependencies {
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")
    implementation("org.opencv:opencv:5.1.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
