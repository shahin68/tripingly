plugins {
    id("pindover.kmp.feature")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.data)
            implementation(projects.core.ui)
            implementation(projects.core.location)
            // System back closes the trip card, which is drawn in the screen's own window (no Dialog).
            implementation(libs.navigationevent.compose)
        }
        androidMain.dependencies {
            implementation(libs.playServices.maps)
            implementation(libs.maps.compose)
            implementation(libs.androidx.camera.camera2)
            implementation(libs.androidx.camera.lifecycle)
            implementation(libs.androidx.camera.compose)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
            implementation(libs.robolectric)
            implementation(libs.compose.uiTest)
            implementation(libs.androidx.compose.uiTestManifest)
            // ui-test brings Espresso 3.5, which reflects on InputManager.getInstance(), gone in SDK 37; 3.7 fixed it.
            implementation(libs.androidx.espresso.core)
        }
    }
}

tasks.withType<Test>().configureEach {
    // MapStyleTest compares the app's map colours with Google Cloud's.
    inputs.dir(rootProject.file("docs/map-style"))
    // Robolectric pokes at JDK internals (e.g. jdk.internal.access.SharedSecrets) that are
    // module-encapsulated by default on JDK 17+.
    jvmArgs(
        "--add-opens=java.base/java.lang=ALL-UNNAMED",
        "--add-opens=java.base/java.util=ALL-UNNAMED",
        "--add-opens=java.base/java.io=ALL-UNNAMED",
        "--add-opens=java.base/java.security=ALL-UNNAMED",
        "--add-opens=java.base/java.text=ALL-UNNAMED",
        "--add-opens=java.base/java.util.concurrent.atomic=ALL-UNNAMED",
        "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
        "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED"
    )
}
