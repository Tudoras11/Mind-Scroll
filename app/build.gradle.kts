plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "ro.tudoras11.mindscroll"
    compileSdk = 35

    defaultConfig {
        applicationId = "ro.tudoras11.mindscroll"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:srs"))
    implementation(project(":core:data"))
    implementation(project(":core:sync"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:feed"))
    implementation(project(":feature:quiz"))
    implementation(project(":feature:topics"))
    implementation(project(":feature:stats"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}

// Conținutul din repo intră în APK ca seed (assets/seed/), ca aplicația să meargă offline de la prima pornire.
val seedDir = layout.buildDirectory.dir("generated/seed")
val buildSeedContent by tasks.registering(Exec::class) {
    dependsOn(":tools:content-cli:installDist")
    val content = rootProject.file("content")
    val out = seedDir.get().dir("seed").asFile
    inputs.dir(content)
    inputs.dir(rootProject.file("tools/content-cli/build/install"))
    outputs.dir(out)
    doFirst { delete(out) }
    commandLine(
        rootProject.file("tools/content-cli/build/install/content-cli/bin/content-cli").path,
        "build", content.path, out.path,
    )
}
android.sourceSets["main"].assets.srcDir(seedDir)
tasks.named("preBuild") { dependsOn(buildSeedContent) }
