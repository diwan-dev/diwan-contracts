plugins {
    id("diwan.java-library")
}

description = "Diwan Contracts Testing: contract test kits for Diwan interfaces."

// Gradle knows a project by group and name. Without its own group this module and the testing module
// of another Diwan package are both org.aristonis:testing, and a source build of both resolves to
// the wrong one. The published coordinates do not change: the shared plugin reads the group before
// this line runs.
group = "org.aristonis.contracts"

dependencies {
    api(project(":"))
    testImplementation(testFixtures(project(":")))
}

// The internal package is not API and the module does not export it.
tasks.javadoc {
    exclude("org/aristonis/diwan/contracts/testing/internal/**")
}
