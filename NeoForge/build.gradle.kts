plugins {
	id("dev.architectury.loom-no-remap")
}

repositories {
	maven(url = "https://maven.fabricmc.net/")
	maven(url = "https://maven.neoforged.net/releases/")
	maven {
		name = "CurseMaven"
		url = uri("https://cursemaven.com")
	}
}

base.archivesName.set("puffish-skills-enhanced-neoforge-${project.properties["minecraft_version"]}")
version = "${project.properties["mod_version"]}"
group = "${project.properties["maven_group"]}"

evaluationDependsOn(":Common")

java {
	toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

dependencies {
	minecraft("com.mojang:minecraft:${project.properties["minecraft_version"]}")
	neoForge("net.neoforged:neoforge:${project.properties["neoforge_version"]}")
	compileOnly("curse.maven:apricityui-1470115:9824614")
	runtimeOnly("curse.maven:apricityui-1470115:9824614")
	compileOnly("curse.maven:puffish-skills-835091:9101394")
	runtimeOnly("curse.maven:puffish-skills-835091:9101394")
	implementation(project(":Common"))
}

tasks.processResources {
	from(project(":Common").sourceSets.main.get().resources)
	inputs.property("version", project.properties["mod_version"])
	filesMatching("META-INF/neoforge.mods.toml") {
		expand(mapOf("version" to project.properties["mod_version"]))
	}
}

tasks.compileJava {
	source(project(":Common").sourceSets.main.get().java)
}
