// SPDX-License-Identifier: CC-BY-4.0
// SPDX-FileCopyrightText: Axle Coffee <contact@axle.coffee>
package coffee.axle.blahaj.setup

import net.fabricmc.loom.api.LoomGradleExtensionAPI
import coffee.axle.blahaj.BlahajBuild
import coffee.axle.blahaj.data.VersionResolver
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.dsl.DependencyHandler
import org.gradle.kotlin.dsl.DependencyHandlerScope
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.the
import systems.manifold.ManifoldExtension
import java.io.File

fun DependencyHandler.minecraft(dependencyNotation: Any) = add("minecraft", dependencyNotation)
fun DependencyHandler.implementation(dependencyNotation: Any) = add("implementation", dependencyNotation)
fun DependencyHandler.compileOnly(dependencyNotation: Any) = add("compileOnly", dependencyNotation)
fun DependencyHandler.annotationProcessor(dependencyNotation: Any) = add("annotationProcessor", dependencyNotation)
fun DependencyHandler.modImplementation(dependencyNotation: Any) = add("modImplementation", dependencyNotation)
fun DependencyHandler.modApi(dependencyNotation: Any) = add("modApi", dependencyNotation)
fun DependencyHandler.modRuntimeOnly(dependencyNotation: Any) = add("modRuntimeOnly", dependencyNotation)
fun DependencyHandler.modCompileOnly(dependencyNotation: Any) = add("modCompileOnly", dependencyNotation)
fun DependencyHandler.runtimeOnly(dependencyNotation: Any) = add("runtimeOnly", dependencyNotation)
fun DependencyHandler.include(dependencyNotation: Any) = add("include", dependencyNotation)
fun DependencyHandler.vineflowerDecompilerClasspath(dependencyNotation: Any) = add("vineflowerDecompilerClasspath", dependencyNotation)

fun DependencyHandler.modCompileOnlyNonTransitive(dependencyNotation: String) =
    add("modCompileOnly", (create(dependencyNotation) as ExternalModuleDependency).also { it.isTransitive = false })

fun dependencies(template: BlahajBuild): DependencyHandlerScope.() -> Unit = { val outerDependencyHandler = this.dependencies; template.apply {
    minecraft("com.mojang:minecraft:${mod.mcVersion}")

    implementation(annotationProcessor("systems.manifold:manifold-preprocessor:${project.extensions.getByType<ManifoldExtension>().manifoldVersion.get()}")!!)
    compileOnly("org.projectlombok:lombok:1.18.44")
    annotationProcessor("org.projectlombok:lombok:1.18.44")


    if (template.config.yarn || setting("options.yarn"))
    {
        if (mod.isFabric) {
            add("mappings", getYarnVersion(mod.mcVersion))
        }
        else if (mod.isForge) {
            add("mappings", getYarnVersion(mod.mcVersion) + ":v2")
        }
        else if (mod.isNeo) {
            add("mappings", project.the<LoomGradleExtensionAPI>().layered {
                mappings(getYarnVersion(mod.mcVersion))
                mappings("dev.architectury:yarn-mappings-patch-neoforge:1.21+build.4")
            })
        }
    }
    else if (mod.mcVersion.startsWith("26.")) {
        if (mod.isFabric) {
            project.the<LoomGradleExtensionAPI>().noIntermediateMappings()
        }
        // NeoForge/Forge 26.x uses loom-no-remap
    }
    else {
        add("mappings", project.the<LoomGradleExtensionAPI>().layered {
            officialMojangMappings()
            val parchmentVersion = when (mod.mcVersion) {
                "1.18.2" -> "1.18.2:2022.11.06"
                "1.19.2" -> "1.19.2:2022.11.27"
                "1.20.1" -> "1.20.1:2023.09.03"
                "1.21.1" -> "1.21:2024.07.28"
                "1.21.4" -> "1.21.4:2024.12.22"
                "1.21.10" -> "1.21.10:2025.10.12"
                "1.21.11" -> "1.21.11:2025.12.20"
                else -> ""
            }
            if (parchmentVersion.isNotEmpty()) {
                parchment("org.parchmentmc.data:parchment-$parchmentVersion@zip")
            }
        })
    }

    val depsHandler = settings
    depsHandler.build = this
    depsHandler.mod = this.mod
    depsHandler.loader = this.loader
    depsHandler.mc = this.mod.mcVersion
    depsHandler.deps = outerDependencyHandler

    if (!depsHandler.isConfigured)
    {
        if (settings.customConfigure != null) settings.customConfigure?.let { it(settings) } else settings.configure()
        depsHandler.isConfigured = true
    }

    depsHandler.blahajDependencies.forEach { it.internalApply() }

    depsHandler.addGlobal()

    if (setting("options.txnilib"))
    {
        val txniLibVersion = project.properties["options.txnilib_version"].toString()
        modImplementation(depsHandler.modloaderRequired("toni.%s:${mod.loader}-${mod.mcVersion}:%s", "txnilib", txniLibVersion))
    }

    if (setting("options.mocha")) {
        val mochaVersion = project.properties["options.mocha_version"].toString()
        val mochaDep = depsHandler.modloaderRequired("coffee.axle.mocha:mocha-%s:%s", mod.mcVersion, mochaVersion)
        if (setting("options.mocha_include")) {
            include(modImplementation(mochaDep)!!)
        } else {
            modImplementation(mochaDep)
        }
    }

    if (setting("options.latte")) {
        val latteVersion = project.properties["options.latte_version"].toString()
        val latteDep = "coffee.axle.latte:latte:$latteVersion"
        if (setting("options.latte_include")) {
            include(modImplementation(latteDep)!!)
        } else {
            modImplementation(latteDep)
        }
    }

    if (mod.isFabric) {
        getVersion("deps.modmenu")?.let { modImplementation(depsHandler.modrinth("modmenu", it)) }

        depsHandler.addFabric()
        modImplementation("net.fabricmc.fabric-api:fabric-api:${getVersion("deps.fapi")}")
        modImplementation("net.fabricmc:fabric-loader:${getVersion("deps.fabric_loader")}")

        resolveFlk(template)?.let { modImplementation("net.fabricmc:fabric-language-kotlin:$it") }

//        if (setting("runtime.sodium"))
//            modRuntimeOnly(depsHandler.modrinth("sodium", when (mod.mcVersion) {
//                "1.21.1" -> "mc1.21-0.6.0-beta.1-fabric"
//                "1.20.1" -> "mc1.20.1-0.5.11"
//                else -> null
//            }))

        // JarJar Forge Config API
        if (setting("options.forgeconfig"))
            include(
                when (mod.mcVersion) {
                    "1.19.2" -> modApi("net.minecraftforge:forgeconfigapiport-fabric:${getVersion("deps.forgeconfigapi")}")
                    else -> modApi("fuzs.forgeconfigapiport:forgeconfigapiport-fabric:${getVersion("deps.forgeconfigapi")}")
                }!!
            )
    }

    if (mod.isForge) {
        depsHandler.addForge()
        add("forge", "net.minecraftforge:forge:${mod.mcVersion}-${getVersion("deps.fml")}")
    }

    if (mod.isNeo) {
        depsHandler.addNeo()
        add("neoForge", "net.neoforged:neoforge:${getVersion("deps.fml")}")

        template.loom.neoForge {
            // Configure the NeoForge specific loom settings here if needed
        }

//        if (setting("runtime.sodium"))
//            runtimeOnly(depsHandler.modrinth("sodium", "mc1.21-0.6.0-beta.1-neoforge"))
    }

    vineflowerDecompilerClasspath("org.vineflower:vineflower:1.10.1")
}}

fun getYarnVersion(mcVersion: String): String = when (mcVersion) {
    "1.18.2" -> "net.fabricmc:yarn:1.18.2+build.4"
    "1.19.2" -> "net.fabricmc:yarn:1.19.2+build.28"
    "1.20.1" -> "net.fabricmc:yarn:1.20.1+build.10"
    "1.21.1" -> "net.fabricmc:yarn:1.21.1+build.3"
    "1.21.4" -> "net.fabricmc:yarn:1.21.4+build.4"
    else -> ""
}

private val kotlinPluginVersionRegex = Regex("""kotlin\("(?:jvm|plugin\.serialization)"\) version "([^"]+)"""")

// FLK releases bundle the Kotlin they were built with (1.14.2+kotlin.2.4.21) and a Kotlin compiler
// can't read metadata newer than itself, so the 2.4 default covers any compiler up to 2.4.
// Only chase a newer series when the mod actually declares it, via config or settings.gradle.kts.
private fun resolveFlk(template: BlahajBuild): String? {
    val project = template.project
    val default = template.getVersion("deps.flk")?.toString()

    val requested = template.config.kotlinVersion
        ?: project.declaredKotlinVersion()?.takeIf { it.isNewerThan(default?.kotlinSeries() ?: listOf(2, 4)) }
        ?: return default

    val series = requested.split('.').take(2).joinToString(".")
    return VersionResolver.resolveFlkForKotlin(series)
        ?: default.also { project.logger.warn("[Blahaj] No FLK release bundles Kotlin $series, falling back to $it") }
}

private fun String.kotlinSeries(): List<Int> =
    substringAfter("+kotlin.", "").split('.').map { it.toIntOrNull() ?: Int.MAX_VALUE }

private fun String.isNewerThan(other: List<Int>): Boolean {
    val parts = split('.').map { it.toIntOrNull() ?: 0 }
    for (i in parts.indices) {
        val otherPart = other.getOrElse(i) { 0 }
        if (parts[i] != otherPart) return parts[i] > otherPart
    }
    return parts.size > other.size
}

private fun Project.declaredKotlinVersion(): String? {
    for (name in listOf("settings.gradle.kts", "settings.gradle")) {
        val file = File(rootDir, name)
        if (file.exists()) return kotlinPluginVersionRegex.find(file.readText())?.groupValues[1]
    }
    return null
}