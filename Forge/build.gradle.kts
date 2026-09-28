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

base.archivesName.set("${project.properties["archives_base_name"]}")
version = "${project.properties["mod_version"]}-${project.properties["minecraft_version"]}-forge"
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
	modRuntimeOnly("curse.maven:puffish-skills-835091:8547668")
	implementation(project(path = ":Common", configuration = "namedElements"))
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
