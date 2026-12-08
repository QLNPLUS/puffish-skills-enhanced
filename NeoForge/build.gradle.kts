plugins {
	id("dev.architectury.loom")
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
	toolchain.languageVersion.set(JavaLanguageVersion.of(21))
}

dependencies {
	minecraft("com.mojang:minecraft:${project.properties["minecraft_version"]}")
	mappings(loom.layered {
		mappings("net.fabricmc:yarn:${project.properties["yarn_mappings"]}:v2")
		mappings(file("../mappings/neoforge-1.21.1.tiny")) {
			fallbackNamespaces("official", "named")
			mergeNamespace("official")
		}
	})
	neoForge("net.neoforged:neoforge:${project.properties["neoforge_version"]}")
	modCompileOnly("curse.maven:apricityui-1470115:9034838")
	modRuntimeOnly("curse.maven:apricityui-1470115:9034838")
	modCompileOnly("curse.maven:puffish-skills-835091:8941352")
	modRuntimeOnly("curse.maven:puffish-skills-835091:8941352")
	implementation(project(path = ":Common", configuration = "namedElements"))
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
