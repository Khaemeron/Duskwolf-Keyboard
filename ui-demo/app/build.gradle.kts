plugins { id("com.android.application") }

android {
    namespace = "hu.keyboard.proof"
    compileSdk = 36
    ndkVersion = "27.2.12479018"
    defaultConfig {
        applicationId = "hu.keyboard.proof.kiba"
        minSdk = 34
        targetSdk = 36
        // Phones are arm64; the emulator test passes -PtestAbi=x86_64.
        ndk { abiFilters += providers.gradleProperty("testAbi").getOrElse("arm64-v8a") }
        versionCode = 1
        versionName = "Kiba 1"
    }
    buildTypes {
        release {
            // R8 removes unused code and optimizes the rest.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // No key is stored: each build gets a throwaway one.
            signingConfig = signingConfigs.getByName("debug")
        }
        debug { applicationIdSuffix = ".debug" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Unit tests load the Rust library built for this computer (cargo build --release in ui-demo/rust).
tasks.withType<Test>().configureEach {
    systemProperty("java.library.path", rootProject.file("rust/target/release").absolutePath)
}

// The app itself has no library dependencies; these are for tests only.
dependencies { testImplementation("junit:junit:4.13.2") }
