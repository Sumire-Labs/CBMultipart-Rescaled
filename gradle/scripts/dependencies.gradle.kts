import com.cleanroommc.gradle.api.ext.CleanroomExtension

val cleanroom = extensions.getByType<CleanroomExtension>()

repositories {
    // CleanroomGradle supplies CleanroomMC, Mojang and Maven Central.
    exclusiveContent {
        forRepository { maven("https://curse.cleanroommc.com") { name = "CleanroomCurseMaven" } }
        filter { includeGroup("curse.maven") }
    }
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") { name = "Modrinth" } }
        filter { includeGroup("maven.modrinth") }
    }
    // The maintained Cleanroom CCL release is available as a GitHub artifact.
    exclusiveContent {
        forRepository {
            ivy("https://github.com/Refitbench/CodeChickenLib/releases/download") {
                name = "CodeChickenLibReleases"
                patternLayout { artifact("[revision]/[artifact]-[revision]-universal.[ext]") }
                metadataSources { artifact() }
            }
        }
        filter { includeModule("codechicken.lib", "codechickenlib") }
    }
    mavenCentral()
    maven("https://maven.arcseekers.com/releases") {
        metadataSources { mavenPom(); artifact() }
    }
    maven("https://maven.covers1624.net")
    maven("https://maven.cleanroommc.com") {
        content { includeGroup("mezz"); includeGroup("codechicken") }
        metadataSources { mavenPom(); artifact() }
    }
    // CleanroomGradle's own property: lets mavenLocal() serve the groups of its exclusive repositories too.
    if (providers.gradleProperty("cg.repos.enableLocal").orElse("false").get().toBoolean()) mavenLocal()
}

dependencies {
    // SRG Mod (deobfuscated by CleanroomGradle): add("implementation", cleanroom.deobf("curse.maven:had-enough-items-557549:4543375"))
    // Local SRG Mod: add("compileOnly", cleanroom.deobf(files("libs/other-mod.jar")))
    // MCP development jar: add("implementation", "group:artifact:version:dev")
    // Ordinary library: add("implementation", "group:artifact:version")
    // Embedded jar: add("contain", "group:artifact:version")
    // Shaded library (enable_shadow=true): add("shade", "group:artifact:version")
    // Relocation rules go in extra.gradle.kts.
    val scalaVersion = providers.gradleProperty("scala_version").get()
    // Use Scala's container/name-table reader, without resolving trees or method bodies.
    // The reader must be available in installed jars as well as development runs.
    add("contain", "org.scala-lang:scala3-compiler_3:$scalaVersion") {
        exclude(group = "org.scala-lang", module = "scala3-library_3")
        exclude(group = "org.scala-lang", module = "scala-library")
        // Cleanroom already ships ASM (asm, tree, commons, util, analysis), so the jar doesn't embed another copy.
        exclude(group = "org.ow2.asm")
    }
    add("runtimeOnly", (cleanroom.deobf("curse.maven:scalar-1012168:${providers.gradleProperty("scalar_file").get()}") as ModuleDependency).apply {
        isTransitive = false
    })
    add("implementation", cleanroom.deobf("codechicken.lib:codechickenlib:${providers.gradleProperty("ccl_version").get()}"))
    // Plain ASM utility library, needed by the generated mixin compiler in production.
    add("contain", "codechicken:ChickenASM:${providers.gradleProperty("cc_asm_version").get()}") { isTransitive = false }
    add("implementation", cleanroom.deobf("mezz:jei:${providers.gradleProperty("jei_version").get()}@jar"))
}
