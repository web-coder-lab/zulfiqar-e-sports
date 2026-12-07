// Add to android-app/app/build.gradle.kts. Keep existing versions/catalog conventions consistent.
dependencies {
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    // Keep the Room compiler on the same version via KSP in the existing app build.
}
