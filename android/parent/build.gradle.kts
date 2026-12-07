plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
 namespace = "vn.familycare.parent"
 compileSdk = 35
 defaultConfig { applicationId = "vn.familycare.parent"; minSdk = 26; targetSdk = 35; versionCode = 4; versionName = "2.0.0-dev"; testInstrumentationRunner = "vn.familycare.parent.ManagerInstrumentation" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
 buildFeatures { buildConfig = true }
 sourceSets["main"].java.srcDir("../shared/src/main/java")
 sourceSets["main"].res.srcDir("../shared/src/main/res")
 defaultConfig {
  val endpoint = providers.gradleProperty("familyCareBackendUrl").orElse("https://backend-not-configured.invalid").get()
  buildConfigField("String", "BACKEND_URL", "\"${endpoint.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
 }
 buildTypes {
  getByName("debug") {
   val debugEndpoint = providers.gradleProperty("familyCareDebugBackendUrl").orElse("http://10.0.2.2:5173").get()
   buildConfigField("String", "BACKEND_URL", "\"${debugEndpoint.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
  }
 }
}
