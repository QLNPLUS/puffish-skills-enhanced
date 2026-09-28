pluginManagement {
	repositories {
		maven(url = "https://maven.fabricmc.net/")
		maven(url = "https://maven.minecraftforge.net/")
		maven(url = "https://maven.architectury.dev/")
		mavenCentral()
		gradlePluginPortal()
	}
}

plugins {
	id("dev.architectury.loom") version "1.6.422" apply false
}

rootProject.name = "可视化技能树编辑器"

include("Common", "Forge")
