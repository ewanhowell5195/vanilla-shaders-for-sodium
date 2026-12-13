plugins {
	id("dev.kikugie.loom-back-compat")
}

val modId = sc.properties["mod.id"]
val javaVersion = sc.properties["mod.java"].toInt()

version = sc.properties["mod.version"]
base.archivesName = "${rootProject.name}-fabric-${sc.current.version}"

repositories {
	maven("https://maven.caffeinemc.net/releases") { name = "CaffeineMC" }
}

sourceSets.main {
	java.srcDir(rootProject.file("src/fabric/java"))
	resources.srcDir(rootProject.file("src/fabric/resources"))
}

loom {
	mods {
		register(modId) {
			sourceSet(sourceSets.main.get())
		}
	}
}

dependencies {
	minecraft("com.mojang:minecraft:${sc.current.version}")
	loomx.applyMojangMappings()
	modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
	modImplementation("net.caffeinemc:sodium-fabric:${sc.properties["deps.sodium"]}")
	modCompileOnly("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")
	modLocalRuntime("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")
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
	"loader" to sc.properties["deps.fabric_loader"],
	"sodium" to sc.properties["deps.sodium"].substringBefore('+')
)

tasks.processResources {
	val properties = resourceProperties
	inputs.properties(properties)
	filesMatching(listOf("fabric.mod.json", "*.mixins.json")) { expand(properties) }
}
