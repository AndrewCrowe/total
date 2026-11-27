// Runs totalc on src/main/total before compileJava and adds its output to the main source set.
// This is the manual setup the design doc describes until the Gradle plugin exists; Maven users can do the
// same with an exec step that runs `totalc --total-src src/main/total --out <generated sources dir>`.

val totalSrc = layout.projectDirectory.dir("src/main/total")
val totalOut = layout.buildDirectory.dir("generated/sources/total/main/java")

val totalc: Configuration by configurations.creating {
    isCanBeConsumed = false
}

dependencies {
    add("totalc", project(":total-compiler"))
    add("implementation", project(":total-runtime"))
}

val toolchains = extensions.getByType<JavaToolchainService>()

val compileTotal = tasks.register<JavaExec>("compileTotal") {
    description = "Compiles .tl files to Java with totalc."
    group = "build"
    classpath = totalc
    mainClass.set("total.compiler.Main")
    javaLauncher.set(toolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(21))
    })
    val src = totalSrc.asFile
    val out = totalOut.get().asFile
    args("--total-src", src.absolutePath, "--out", out.absolutePath)
    inputs.dir(totalSrc).withPropertyName("totalSources")
    outputs.dir(totalOut).withPropertyName("generatedJava")
}

extensions.getByType<SourceSetContainer>().named("main") {
    java.srcDir(compileTotal)
}

tasks.withType<JavaCompile>().configureEach {
    // Generated code and the runtime target Java 17, so Java 17 projects can use them.
    options.release.set(17)
}
