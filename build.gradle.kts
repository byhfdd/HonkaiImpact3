plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

val musicPack = tasks.register<Zip>("musicPack") {
    group = "build"
    description = "Packages the original music discs as a standalone Minecraft resource pack."
    archiveBaseName.set(providers.gradleProperty("customArchiveBaseName").map { "$it-MusicPack" })
    archiveVersion.set(providers.gradleProperty("modVersion"))
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
    from(layout.projectDirectory.dir("src/musicPack/resources"))
}

tasks.named("assemble") {
    dependsOn(musicPack)
}

tasks.named<Test>("test") {
    useJUnit()
}

tasks.named<JavaExec>("runClient") {
    jvmArgs("-noverify")
}

tasks.named<JavaExec>("runServer") {
    jvmArgs("-noverify")
}
