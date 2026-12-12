plugins {
    id("diwan.java-library")
}

description = "Diwan Contracts Testing: contract test kits for Diwan interfaces."

dependencies {
    api(project(":"))
}

// No tests of its own: the kit is measured from the root project's coverage run.
tasks.jacocoTestCoverageVerification {
    enabled = false
}
