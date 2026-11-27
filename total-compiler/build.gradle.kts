plugins {
    application
    antlr
}

description = "The totalc compiler. Java 21."

dependencies {
    antlr("org.antlr:antlr4:4.13.2")
    implementation("org.antlr:antlr4-runtime:4.13.2")

    testImplementation(project(":total-runtime"))
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.junit.jupiter:junit-jupiter-params")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// The antlr plugin puts the full ANTLR tool on the api/compile classpath; keep only the runtime.
configurations {
    api {
        setExtendsFrom(extendsFrom.filter { it.name != "antlr" })
    }
}

tasks.generateGrammarSource {
    arguments.addAll(listOf("-visitor", "-no-listener", "-package", "total.compiler.parser"))
    outputDirectory = layout.buildDirectory.dir("generated-src/antlr/main/total/compiler/parser").get().asFile
}

application {
    mainClass.set("total.compiler.Main")
    applicationName = "totalc"
}

val rootDir = rootProject.layout.projectDirectory
val updateGolden = providers.gradleProperty("updateGolden").isPresent

tasks.test {
    // Only the corpus sources are inputs; tests/accept/build belongs to the :accept project.
    inputs.dir(rootDir.dir("tests/reject")).withPropertyName("rejectCorpus")
    inputs.dir(rootDir.dir("tests/accept/src/main/total")).withPropertyName("acceptCorpus")
    inputs.dir(rootDir.dir("examples/src/main/total")).withPropertyName("examples")
    inputs.files(rootDir.dir("tests/golden").asFileTree).withPropertyName("golden")
    systemProperty("total.testsDir", rootDir.dir("tests").asFile.absolutePath)
    systemProperty("total.rootDir", rootDir.asFile.absolutePath)
    systemProperty("total.updateGolden", updateGolden.toString())
    if (updateGolden) {
        outputs.upToDateWhen { false }
    }
}
