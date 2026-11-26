// :cli — точка входа: аргументы, вывод отчётов и код завершения. Расчёты берёт из :core.
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(25)
    compilerOptions { allWarningsAsErrors.set(true) }
}

dependencies {
    implementation(project(":core"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.launcher)
}

application {
    mainClass.set("analyzer.cli.MainKt")
    applicationName = "repo-analyzer"
}

tasks.test {
    useJUnitPlatform()
    systemProperty("repo.root", rootProject.projectDir.absolutePath)
    testLogging { events("passed", "skipped", "failed") }
}

tasks.named<JavaExec>("run") { workingDir = rootProject.projectDir }
