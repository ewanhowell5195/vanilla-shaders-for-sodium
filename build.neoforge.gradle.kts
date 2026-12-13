import dev.kikugie.stonecutter.controller.task.StonecutterTaskMutexService

plugins {
	id("net.neoforged.moddev") version "2.0.149"
}

val modId = sc.properties["mod.id"]
val javaVersion = sc.properties["mod.java"].toInt()

version = sc.properties["mod.version"]
base.archivesName = "${rootProject.name}-neoforge-${sc.current.version}"

repositories {
	maven("https://maven.caffeinemc.net/releases") { name = "CaffeineMC" }
}

sourceSets.main {
	java.srcDir(rootProject.file("src/neoforge/java"))
	resources.srcDir(rootProject.file("src/neoforge/resources"))
}

neoForge {
	version = sc.properties["deps.neoforge"]

	runs {
		register("client") {
			client()
			gameDirectory = file("run")
			providers.gradleProperty("quickPlay").orNull?.let { programArguments.addAll("--quickPlaySingleplayer", it) }
		}
	}

	mods {
		register(modId) {
			sourceSet(sourceSets.main.get())
		}
	}
}

dependencies {
	compileOnly("net.caffeinemc:sodium-neoforge-mod:${sc.properties["deps.sodium"]}")
	runtimeOnly("net.caffeinemc:sodium-neoforge:${sc.properties["deps.sodium"]}")
}

java.toolchain.languageVersion = JavaLanguageVersion.of(javaVersion)

tasks.withType<JavaCompile>().configureEach {
	options.encoding = "UTF-8"
	options.release = javaVersion
}

val resourceProperties = mapOf(
	"version" to sc.properties["mod.version"],
	"minecraft" to sc.properties["mod.minecraft"],
	"java" to javaVersion.toString(),
	"neoforge" to sc.properties["deps.neoforge"],
	"sodium" to sc.properties["deps.sodium"].substringBefore('+')
)

tasks.processResources {
	val properties = resourceProperties
	inputs.properties(properties)
	filesMatching(listOf("META-INF/neoforge.mods.toml", "*.mixins.json")) { expand(properties) }
}

tasks.named("createMinecraftArtifacts") {
	dependsOn("stonecutterGenerate")
	usesService(StonecutterTaskMutexService.create(gradle, name))
}
