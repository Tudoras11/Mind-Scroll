plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin { jvmToolchain(17) }

application { mainClass.set("ro.tudoras11.mindscroll.cli.MainKt") }

dependencies {
    implementation(project(":core:model"))
    testImplementation(libs.kotlin.test)
}

// `--args="validate content"` se rulează din rădăcina repo-ului.
tasks.named<JavaExec>("run") { workingDir = rootDir }
