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

val testsDir = rootProject.layout.projectDirectory.dir("tests")

tasks.test {
    inputs.dir(testsDir).withPropertyName("corpus")
    systemProperty("total.testsDir", testsDir.asFile.absolutePath)
}
