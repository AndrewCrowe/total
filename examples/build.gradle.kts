plugins {
    `java-library`
}

description = "Worked examples from the design doc: a tax calculation and a PNG header parser, with Java callers."

apply(from = rootProject.file("gradle/totalc.gradle.kts"))

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
