pluginManagement {
	repositories {
		maven(url = "https://maven.fabricmc.net/")
		maven(url = "https://maven.neoforged.net/releases/")
		maven(url = "https://maven.architectury.dev/")
		mavenCentral()
		gradlePluginPortal()
	}
}

plugins {
	id("dev.architectury.loom-no-remap") version "1.17.495" apply false
}

rootProject.name = "可视化技能树编辑器"

include("Common", "NeoForge")
