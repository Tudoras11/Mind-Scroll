plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
}

// Un test agățat pică în 10 min, nu consumă tot timeout-ul job-ului din CI.
subprojects {
    tasks.withType<Test>().configureEach { timeout.set(java.time.Duration.ofMinutes(10)) }
}
