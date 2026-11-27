rootProject.name = "total"

include("total-runtime", "total-compiler", "examples", "accept")
project(":accept").projectDir = file("tests/accept")
