// Add to android-app/app/build.gradle.kts, keeping the host version catalog consistent.
dependencies {
    // Already expected from earlier phases:
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    implementation("androidx.compose.material3:material3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // Phase 8 local unit tests:
    testImplementation("junit:junit:4.13.2")
}

// The server-side Phase 8 additions use the dependencies already listed in backend/requirements.txt.
