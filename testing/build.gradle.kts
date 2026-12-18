plugins {
    id("diwan.java-library")
}

description = "Diwan Contracts Testing: contract test kits for Diwan interfaces."

dependencies {
    api(project(":"))
    testImplementation(testFixtures(project(":")))
}

// The internal package is not API and the module does not export it.
tasks.javadoc {
    exclude("org/aristonis/diwan/contracts/testing/internal/**")
}
