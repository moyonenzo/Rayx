import me.modmuss50.mpp.ReleaseType

plugins {
    // This plugin applies the correct loom variant based on the Minecraft version
    id("dev.kikugie.loom-back-compat")
    id("me.modmuss50.mod-publish-plugin")
}

// DO NOT set group = ...!
version = "${sc.properties["mod.version"]}+${sc.current.version}"
base.archivesName = sc.properties["mod.id"]

val requiredJava: JavaVersion = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    sc.current.parsed >= "1.20.5" -> JavaVersion.VERSION_21
    sc.current.parsed >= "1.18" -> JavaVersion.VERSION_17
    sc.current.parsed >= "1.17" -> JavaVersion.VERSION_16
    else -> JavaVersion.VERSION_1_8
}

// This can be used for publishing on Modrinth and Curseforge
val compatibleVersions: List<String> = sc.properties.rawOrNull("mod", "mc_releases")
    ?.asList().orEmpty().map { it.toString() }

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json") // Useful for interface injection
    accessWidenerPath = sc.process(
        rootProject.file("src/main/resources/rayx.ct"),
        "build/processed.ct"
    )

    decompilerOptions.named("vineflower") {
        options.put("mark-corresponding-synthetics", "1") // Adds names to lambdas - useful for mixins
    }

    runConfigs.all {
        preferGradleTask = true
        generateRunConfig = true
        runDirectory = rootProject.file("run/${sc.current.version}")
    }
}

dependencies {
    // Keep compile-time access limited to the modules used by the mod.
    fun fapi(vararg modules: String) {
        for (it in modules) modImplementation(fabricApi.module(it, sc.properties["deps.fabric_api"]))
    }

    minecraft("com.mojang:minecraft:${sc.current.version}")
    // Applies Mojang Mappings on obfuscated versions
    loomx.applyMojangMappings()

    // Use `mod{dependency type}` even on 26.1+ - loom-back-compat converts them
    modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
    fapi("fabric-lifecycle-events-v1", "fabric-key-mapping-api-v1", "fabric-rendering-v1", "fabric-networking-api-v1")
    // The local client must load the same Fabric API bundle as an installed client.
    runtimeOnly("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val rayxJar = loomx.modJar.flatMap { it.archiveFile }
tasks.test {
    useJUnitPlatform()
    inputs.file(rayxJar)
    systemProperty("rayx.jar", rayxJar.get().asFile.absolutePath)
    systemProperty("rayx.game", sc.current.version)
    systemProperty("rayx.version", sc.properties["mod.version"])
    systemProperty("rayx.fabric", sc.properties["deps.fabric_api"].substringBefore('+'))
}

if (providers.gradleProperty("rayxGameTest").isPresent) {
    // Load the real distributable, not the IDE's main classes and resource directories.
    val testedJar = files(rayxJar)
    val gametest = sourceSets.create("gametest") {
        compileClasspath += testedJar + sourceSets.main.get().compileClasspath
        runtimeClasspath += testedJar + configurations.runtimeClasspath.get()
    }
    dependencies {
        add(gametest.compileOnlyConfigurationName, fabricApi.module("fabric-client-gametest-api-v1", sc.properties["deps.fabric_api"]))
    }
    loom.mods {
        create("rayx_test") { sourceSet(gametest) }
    }
    loom.runConfigs.named("client") {
        sourceSet.set(gametest.name)
        runDirectory = rootProject.file("run/gametest/${sc.current.version}")
        jvmArguments.addAll("-Dfabric.client.gametest", "-Dfabric.client.gametest.modid=rayx_test", "-Xmx3G")
        if (providers.gradleProperty("rayxRestart").isPresent) jvmArguments.add("-Drayx.restart=true")
    }
}

java {
    withSourcesJar()
    targetCompatibility = requiredJava
    sourceCompatibility = requiredJava

    toolchain {
        languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
    }
}

tasks {
    withType<ProcessResources>().configureEach {
        val mixinJava = "JAVA_${requiredJava.majorVersion}"
        filesMatching("*.mixins.json") { expand("java" to mixinJava) }
    }

    processResources {
        fun MutableMap<String, String>.register(key: String, property: String) {
            val value: String = sc.properties[property]
            inputs.property(key, value)
            set(key, value)
        }

        val props = buildMap {
            register("id", "mod.id")
            register("name", "mod.name")
            register("version", "mod.version")
            register("minecraft", "mod.mc_compat")
            register("loader", "deps.fabric_loader")
            val api = sc.properties["deps.fabric_api"].substringBefore('+')
            inputs.property("api", api)
            put("api", api)
        }

        filesMatching("fabric.mod.json") { expand(props) }
        // 26.1 and 26.2 use Mojang's GLSL preprocessor and OpenGL vertex IDs.
        val legacyShaders = sc.current.parsed < "26.3"
        inputs.property("legacyShaders", legacyShaders)
        if (legacyShaders) filesMatching("assets/rayx/shaders/core/*") {
            filter { line: String ->
                if (line.startsWith("#extension GL_ARB_separate_shader_objects")) ""
                else line.replace("#include", "#moj_import")
                    .replace("gl_VertexIndex", "gl_VertexID")
                    .replace(Regex("^layout\\(location = [0-9]+\\) "), "")
            }
        }
    }

    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds mod jars and copies results to `build/libs/{mod version}/`"

        inputs.property("version", sc.properties["mod.version"])
        // loomx.mod(Sources)Jar returns the jar task for the applied loom variant
        from(loomx.modJar.flatMap { it.archiveFile }, loomx.modSourcesJar.flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${sc.properties["mod.version"]}"))
    }
}

publishMods {
    val modrinthToken: String? = if (gradle.startParameter.taskNames.any { it.substringAfterLast(':').startsWith("publishMod") })
        env.fetchOrNull("MODRINTH_TOKEN") else null
    val publishMr: Boolean = sc.properties.getAs("publish.modrinth")
    dryRun = sc.properties.getAs<Boolean>("publish.dry_run")
        || (publishMr && modrinthToken == null)
    type = ReleaseType.of(sc.properties["publish.status"])
    file = loomx.modJar.flatMap { it.archiveFile }
    additionalFiles.from(loomx.modSourcesJar.flatMap { it.archiveFile })
    displayName = "${sc.properties["mod.name"]} Fabric ${sc.properties["mod.version"]} for ${sc.current.version}"
    changelog = providers.fileContents(rootProject.layout.projectDirectory.file("CHANGELOG-latest.md")).asText
    modLoaders.add("fabric")

    if (publishMr) modrinth {
        projectId = sc.properties["publish.modrinth_id"]
        accessToken = modrinthToken
        minecraftVersions.addAll(compatibleVersions)
        requires("fabric-api")
    }
}
