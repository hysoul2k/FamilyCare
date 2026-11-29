plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "vn.familycare.child"
    compileSdk = 35
    defaultConfig { applicationId = "vn.familycare.child"; minSdk = 26; targetSdk = 35; versionCode = 3; versionName = "0.2.1-dev"; testInstrumentationRunner = "vn.familycare.child.ChildInstrumentation" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
}
