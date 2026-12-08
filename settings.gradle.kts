pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google(); mavenCentral()
        maven { url = uri("https://ads.maven.yandex.net/"); content { includeGroup("com.yandex.android"); includeGroupAndSubgroups("com.yandex.ads") } }
        maven { url = uri("https://jitpack.io") }
    }
}
rootProject.name = "PSRD"
include(":app")
