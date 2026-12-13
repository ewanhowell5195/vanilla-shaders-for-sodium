pluginManagement {
	repositories {
		mavenCentral()
		gradlePluginPortal()
		maven("https://maven.fabricmc.net/") { name = "Fabric" }
		maven("https://maven.neoforged.net/releases/") { name = "NeoForged" }
		maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
	}
}

plugins {
	id("dev.kikugie.stonecutter") version "0.10.1"
	id("dev.kikugie.loom-back-compat") version "0.4.3"
	id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

stonecutter {
	create(rootProject) {
		val node = Regex("""\[(\w+)\."([^"]+)"]""")
		for (line in settingsDir.resolve("stonecutter.properties.toml").readLines().map { it.trim() }.filter { it.startsWith("[") }) {
			val (loader, version) = node.matchEntire(line)?.destructured ?: throw GradleException("stonecutter.properties.toml table $line is not [<loader>.\"<minecraft>\"]")
			version("$version-$loader", version).buildscript("build.$loader.gradle.kts")
		}
		vcsVersion = "26.4-fabric"
	}
}

rootProject.name = "vanilla-shaders-for-sodium"
