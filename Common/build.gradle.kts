plugins {
	id("dev.architectury.loom")
}

repositories {
	maven(url = "https://maven.fabricmc.net/")
}

base.archivesName.set("${project.properties["archives_base_name"]}")
version = "${project.properties["mod_version"]}-${project.properties["minecraft_version"]}-common"
group = "${project.properties["maven_group"]}"

java {
	sourceCompatibility = JavaVersion.VERSION_17
	targetCompatibility = JavaVersion.VERSION_17
	withSourcesJar()
}

dependencies {
	minecraft("com.mojang:minecraft:${project.properties["minecraft_version"]}")
	mappings("net.fabricmc:yarn:${project.properties["yarn_mappings"]}:v2")
	compileOnly("net.fabricmc:fabric-loader:0.15.11")
	compileOnly("net.fabricmc:sponge-mixin:${project.properties["mixin_version"]}")
}

loom {
	// The Common module contains loader-independent screens and data models.
	// Loader modules compile these sources into their own distributable jar.
}
