plugins {
    `java-library`
}

description = "Programs that must compile, with JUnit tests that call the generated Java."

apply(from = rootProject.file("gradle/totalc.gradle.kts"))

dependencies {
    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
