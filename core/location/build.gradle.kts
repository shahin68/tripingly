plugins {
    id("pindover.kmp.library")
    id("pindover.kmp.compose")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.common)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.koin.core)
        }
        androidMain.dependencies {
            implementation(libs.playServices.location)
            implementation(libs.androidx.activity.compose)
        }
    }
}
