plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
}

// nzbcast:api, so the nzbcast-tv repo can take it from a checkout of this one in a composite build.
group = "nzbcast"

// What a frontend compiles against. The models are common code, for the JVM and for the browser app on WebAssembly;
// the wrapper contract a server frontend implements is JVM only.
kotlin {
    jvmToolchain(17)
    jvm()
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs { browser() }

    sourceSets {
        commonMain.dependencies {
            api(libs.serialization.json)
        }
        jvmMain.dependencies {
            api(libs.ktor.server.core)
        }
    }
}
