plugins {
    id("com.android.application") version "8.9.1" apply false
    id("org.jetbrains.kotlin.android") version "2.1.20" apply false
}

tasks.register("validateReleaseBackend") {
    doLast {
        val value = providers.gradleProperty("familyCareBackendUrl").orNull
            ?: error("Release requires -PfamilyCareBackendUrl=https://your-backend.example")
        val endpoint = java.net.URI(value)
        require(endpoint.scheme == "https" && !endpoint.host.isNullOrBlank() &&
            !endpoint.host.endsWith(".invalid") && !endpoint.host.endsWith(".supabase.co") &&
            endpoint.userInfo == null && endpoint.query == null && endpoint.fragment == null &&
            (endpoint.path.isNullOrEmpty() || endpoint.path == "/") && endpoint.port != 0 && endpoint.port <= 65535) {
            "Release backend must be a valid root HTTPS Family Care API address."
        }
    }
}

subprojects {
    tasks.matching { it.name == "preReleaseBuild" }.configureEach {
        dependsOn(rootProject.tasks.named("validateReleaseBackend"))
    }
}
