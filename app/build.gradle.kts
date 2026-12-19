import java.io.File
import java.time.DateTimeException
import java.time.LocalDate
import java.util.Locale
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
}

fun requireStrictVersionParts(year: Int, month: Int, day: Int, build: Int, sourceLabel: String) {
  if (year !in 2024..2099) {
    throw GradleException("$sourceLabel: APP_VERSION_YEAR ($year) fuera de rango permitido (2024..2099).")
  }
  if (month !in 1..12) {
    throw GradleException("$sourceLabel: APP_VERSION_MONTH ($month) inválido (debe estar en 1..12).")
  }
  if (day !in 1..31) {
    throw GradleException("$sourceLabel: APP_VERSION_DAY ($day) inválido (debe estar en 1..31).")
  }
  if (build !in 1..99) {
    throw GradleException("$sourceLabel: APP_VERSION_BUILD ($build) inválido (debe estar en 1..99).")
  }
  try {
    LocalDate.of(year, month, day)
  } catch (e: DateTimeException) {
    throw GradleException("$sourceLabel: fecha de calendario inválida ($year-$month-$day): ${e.message}", e)
  }
}

val propsFile = rootProject.file("version.properties")
if (!propsFile.exists()) {
  throw GradleException("No se encontró version.properties en la raíz del proyecto (${propsFile.absolutePath}).")
}
val versionProps = Properties().apply {
  propsFile.inputStream().use { load(it) }
}
fun requirePropInt(key: String): Int {
  val raw = versionProps.getProperty(key)?.trim()
    ?: throw GradleException("Falta la propiedad obligatoria '$key' en version.properties.")
  return raw.toIntOrNull()
    ?: throw GradleException("La propiedad '$key' ('$raw') en version.properties debe ser un número entero.")
}

val propYear = requirePropInt("APP_VERSION_YEAR")
val propMonth = requirePropInt("APP_VERSION_MONTH")
val propDay = requirePropInt("APP_VERSION_DAY")
val propBuild = requirePropInt("APP_VERSION_BUILD")
requireStrictVersionParts(propYear, propMonth, propDay, propBuild, "version.properties")

val defaultVersionCode = ((propYear % 100) * 1_000_000) + (propMonth * 10_000) + (propDay * 100) + propBuild
val defaultVersionName = String.format(Locale.US, "%d.%02d.%02d.%d", propYear, propMonth, propDay, propBuild)

val overrideVersionNameRaw = project.findProperty("overrideVersionName")?.toString()?.trim()?.takeIf { it.isNotEmpty() }
val overrideVersionCodeRaw = project.findProperty("overrideVersionCode")?.toString()?.trim()?.takeIf { it.isNotEmpty() }

var expectedOverrideCode: Int? = null
val resolvedVersionName = if (overrideVersionNameRaw != null) {
  val match = Regex("""^(\d{4})\.(\d{2})\.(\d{2})\.(\d{1,2})$""").matchEntire(overrideVersionNameRaw)
    ?: throw GradleException("overrideVersionName '$overrideVersionNameRaw' debe cumplir formato exacto YYYY.MM.DD.N.")
  val ovY = match.groupValues[1].toInt()
  val ovM = match.groupValues[2].toInt()
  val ovD = match.groupValues[3].toInt()
  val ovB = match.groupValues[4].toInt()
  requireStrictVersionParts(ovY, ovM, ovD, ovB, "overrideVersionName")
  expectedOverrideCode = ((ovY % 100) * 1_000_000) + (ovM * 10_000) + (ovD * 100) + ovB
  String.format(Locale.US, "%d.%02d.%02d.%d", ovY, ovM, ovD, ovB)
} else {
  defaultVersionName
}

val resolvedVersionCode = if (overrideVersionCodeRaw != null) {
  val parsed = overrideVersionCodeRaw.toIntOrNull()
    ?: throw GradleException("overrideVersionCode '$overrideVersionCodeRaw' debe ser un entero positivo.")
  if (parsed <= 0) {
    throw GradleException("overrideVersionCode '$parsed' debe ser mayor que 0.")
  }
  if (expectedOverrideCode != null && parsed != expectedOverrideCode) {
    throw GradleException("overrideVersionCode ($parsed) no coincide con el código compacto esperado ($expectedOverrideCode) para '$resolvedVersionName'.")
  }
  parsed
} else {
  expectedOverrideCode ?: defaultVersionCode
}

val robolectricSdk = configurations.create("robolectricSdk") {
  isCanBeConsumed = false
  isCanBeResolved = true
  isTransitive = false
}

val prepareRobolectricSdk = tasks.register<Sync>("prepareRobolectricSdk") {
  from(robolectricSdk)
  into(layout.buildDirectory.dir("robolectric-sdk"))
}

abstract class RobolectricOfflineArgumentProvider : CommandLineArgumentProvider {
  @get:InputDirectory
  @get:PathSensitive(PathSensitivity.NAME_ONLY)
  abstract val sdkDir: DirectoryProperty

  override fun asArguments(): Iterable<String> = listOf(
    "-Drobolectric.offline=true",
    "-Drobolectric.dependency.dir=${sdkDir.get().asFile.absolutePath}",
  )
}

abstract class SyncBundledConfigTask : DefaultTask() {
  @get:InputFile
  @get:PathSensitive(PathSensitivity.NONE)
  abstract val sourceFile: RegularFileProperty

  @get:OutputDirectory
  abstract val outputDir: DirectoryProperty

  @TaskAction
  fun copyConfig() {
    val src = sourceFile.get().asFile
    if (!src.exists() || src.length() == 0L) {
      throw GradleException("Falta ConfCircuitos/luz_isla_config.json o está vacío; no se puede empaquetar la configuración embebida.")
    }
    val destDir = outputDir.get().asFile
    destDir.mkdirs()
    src.copyTo(File(destDir, "luz_isla_config.json"), overwrite = true)
  }
}

val syncBundledConfig = tasks.register<SyncBundledConfigTask>("syncBundledConfig") {
  sourceFile.set(rootProject.layout.projectDirectory.file("ConfCircuitos/luz_isla_config.json"))
  outputDir.set(layout.buildDirectory.dir("generated/bundledConfig/assets"))
}

val gradleObjects = objects

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.luzisla.ijvapp"
    minSdk = 24
    targetSdk = 36
    versionCode = 26120302
    versionName = "2026.12.03.2"

    if (resolvedVersionCode != 26120302) {
      versionCode = resolvedVersionCode
    }
    if (resolvedVersionName != "2026.12.03.2") {
      versionName = resolvedVersionName
    }
    project.findProperty("overrideApplicationId")?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { overrideId ->
      if (!Regex("""^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$""").matches(overrideId)) {
        throw GradleException("overrideApplicationId '$overrideId' no es un ID de paquete Android válido.")
      }
      applicationId = overrideId
    }
  }

  if (project.findProperty("enableAbiSplits")?.toString()?.toBoolean() == true) {
    splits {
      abi {
        isEnable = true
        reset()
        include("armeabi-v7a", "arm64-v8a")
        isUniversalApk = true
      }
    }
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
    isCoreLibraryDesugaringEnabled = true
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all {
        it.maxHeapSize = "2048m"
        val sdkArgProvider = gradleObjects.newInstance(RobolectricOfflineArgumentProvider::class.java).apply {
          sdkDir.fileProvider(prepareRobolectricSdk.map { syncTask -> syncTask.destinationDir })
        }
        it.jvmArgumentProviders.add(sdkArgProvider)
        val failedTests = mutableListOf<String>()
        it.addTestListener(object : org.gradle.api.tasks.testing.TestListener {
          override fun beforeSuite(suite: org.gradle.api.tasks.testing.TestDescriptor) {}
          override fun beforeTest(testDescriptor: org.gradle.api.tasks.testing.TestDescriptor) {}
          override fun afterTest(desc: org.gradle.api.tasks.testing.TestDescriptor, result: org.gradle.api.tasks.testing.TestResult) {
            if (result.resultType == org.gradle.api.tasks.testing.TestResult.ResultType.FAILURE) {
              val msg = "FALLÓ TEST: ${desc.className} > ${desc.name} -> ${result.exception?.message}"
              failedTests.add(msg)
              System.err.println("!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!")
              System.err.println(msg)
              result.exception?.printStackTrace()
              System.err.println("!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!")
            }
          }
          override fun afterSuite(desc: org.gradle.api.tasks.testing.TestDescriptor, result: org.gradle.api.tasks.testing.TestResult) {
            if (desc.parent == null && failedTests.isNotEmpty()) {
              System.err.println("\n========================================================================")
              System.err.println("RESUMEN DE PRUEBAS FALLIDAS (${failedTests.size}):")
              failedTests.forEach { System.err.println("  * $it") }
              System.err.println("========================================================================\n")
            }
          }
        })
        it.testLogging {
          events("started", "passed", "skipped", "failed")
          showExceptions = true
          showCauses = true
          showStackTraces = true
          exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
      }
    }
  }
  sourceSets {
    getByName("debug").assets.directories.add("$projectDir/schemas")
    getByName("test").assets.directories.add("$projectDir/schemas")
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

androidComponents {
  onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(syncBundledConfig, SyncBundledConfigTask::outputDir)
  }
}

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
  arg("room.incremental", "true")
}

dependencies {
  robolectricSdk("org.robolectric:android-all-instrumented:16-robolectric-13921718-i7")
  coreLibraryDesugaring(libs.desugar.jdk.libs)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.graphics.shapes)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.okhttp)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.room.testing)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
}
