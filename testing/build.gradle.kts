plugins {
    id("diwan.java-library")
}

description = "Diwan Contracts Testing: contract test kits for Diwan interfaces."

dependencies {
    api(project(":"))
    testImplementation(testFixtures(project(":")))
}
