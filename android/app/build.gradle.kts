plugins {
    id("com.android.application") version "8.11.1"
    id("org.jetbrains.kotlin.android") version "2.2.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21"
}

// Versão e endereços têm um dono só: o app do PC.
val versao = Regex("""(?m)^VERSAO = "([^"]+)\"""").find(rootDir.resolve("../hol/__init__.py").readText())!!.groupValues[1]
// 1.4.0 = 10400. O Android só instala por cima um número maior.
val codigo = versao.split(".").map { it.toInt() }.let { (maior, menor, correcao) ->
    if (menor > 99 || correcao > 99) throw GradleException("VERSAO $versao: minor and patch go up to 99")
    maior * 10000 + menor * 100 + correcao
}
val projeto = groovy.json.JsonSlurper().parse(rootDir.resolve("../projeto.json")) as Map<*, *>

android {
    namespace = "io.github.nuccig.hilohelper"
    compileSdk = 35
    defaultConfig {
        applicationId = "io.github.nuccig.hilohelper"
        minSdk = 30
        targetSdk = 35
        versionCode = codigo
        versionName = versao
        buildConfigField("String", "VERSAO", "\"$versao\"")
        buildConfigField("String", "REPO", "\"${projeto["REPO"]}\"")
        buildConfigField("String", "BMC_URL", "\"${projeto["BMC_URL"]}\"")
        buildConfigField("String", "SITE_URL", "\"${projeto["SITE_URL"]}\"")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // Não vai no defaultConfig: as listas de lá e daqui se somam.
    buildTypes {
        release { ndk { abiFilters += "arm64-v8a" } }                            // celular de 64 bits
        debug { ndk { abiFilters += listOf("arm64-v8a", "x86_64") } }          // e o emulador
    }
    packaging { jniLibs { useLegacyPackaging = true } }          // bibliotecas comprimidas: APK bem menor
    androidResources { noCompress += "onnx" }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    // Modelos e golden vêm de `python -m android.preparar`; as referências são as mesmas do app do PC.
    sourceSets {
        getByName("main").assets.srcDirs(
            "../gerado/app", "../../hol/referencias", "../../hol/idiomas", layout.buildDirectory.dir("frases-do-site"),
        )
        getByName("androidTest").assets.srcDirs("../gerado/teste", "../../.github/ISSUE_TEMPLATE")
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
// As novidades são as frases do site. Em `site/`: os nomes dos arquivos são os de hol/idiomas/.
val frasesDoSite = tasks.register<Sync>("frasesDoSite") {
    from("../../site/idiomas") { include("*.json") }
    into(layout.buildDirectory.dir("frases-do-site/site"))
}
tasks.named("preBuild") { dependsOn(conferirGerado, frasesDoSite) }

dependencies {
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")
    implementation("org.opencv:opencv:5.1.0")
    val compose = platform("androidx.compose:compose-bom:2025.08.00")
    implementation(compose)
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.10.1")
    androidTestImplementation(compose)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
