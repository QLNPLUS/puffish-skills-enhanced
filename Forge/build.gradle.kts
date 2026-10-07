plugins {
	id("dev.architectury.loom")
}

repositories {
	maven(url = "https://maven.fabricmc.net/")
	maven(url = "https://maven.sighs.cc/repository/maven-public/")
	maven {
		name = "CurseMaven"
		url = uri("https://cursemaven.com")
	}
}

base.archivesName.set("puffish-skills-enhanced-forge-${project.properties["minecraft_version"]}")
version = "${project.properties["mod_version"]}"
group = "${project.properties["maven_group"]}"

evaluationDependsOn(":Common")

java {
	sourceCompatibility = JavaVersion.VERSION_17
	targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
	minecraft("com.mojang:minecraft:${project.properties["minecraft_version"]}")
	mappings("net.fabricmc:yarn:${project.properties["yarn_mappings"]}:v2")
	forge("net.minecraftforge:forge:${project.properties["minecraft_version"]}-${project.properties["forge_version"]}")
	compileOnly("net.fabricmc:fabric-loader:0.15.11")
	modCompileOnly("com.sighs:ApricityUI-forge-1.20.1:1.2.5")
	modRuntimeOnly("com.sighs:ApricityUI-forge-1.20.1:1.2.5")
	// Compile-only: the mixin that narrows the stock skill tree's hit boxes needs Pufferfish's own types.
	modCompileOnly("curse.maven:puffish-skills-835091:8547668")
	modRuntimeOnly("curse.maven:puffish-skills-835091:8547668")
	implementation(project(path = ":Common", configuration = "namedElements"))
}

loom {
	// Forge only registers a mixin config that is declared here: Loom writes it into the jar's MixinConfigs
	// manifest attribute and injects it for the dev run. Without this the mixins are silently never applied.
	forge {
		mixinConfig("puffish_skills_enhanced.mixins.json")
	}
}

tasks.processResources {
	from(project(":Common").sourceSets.main.get().resources)
	inputs.property("version", project.properties["mod_version"])
	filesMatching("META-INF/mods.toml") {
		expand(mapOf("version" to project.properties["mod_version"]))
	}
}

tasks.compileJava {
	source(project(":Common").sourceSets.main.get().java)
}
