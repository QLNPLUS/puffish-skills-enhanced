plugins {
	id("dev.architectury.loom-no-remap")
}

repositories {
	maven(url = "https://maven.fabricmc.net/")
}

base.archivesName.set("${project.properties["archives_base_name"]}")
version = "${project.properties["mod_version"]}-${project.properties["minecraft_version"]}-common"
group = "${project.properties["maven_group"]}"

java {
	toolchain.languageVersion.set(JavaLanguageVersion.of(25))
	withSourcesJar()
}

dependencies {
	minecraft("com.mojang:minecraft:${project.properties["minecraft_version"]}")
}

loom {
	// The Common module contains loader-independent screens and data models.
	// Loader modules compile these sources into their own distributable jar.
}
