pluginManagement {
    repositories {
        // Mirrors before maven.org: plugin resolution (KSP/Hilt/AGP markers) 429s otherwise.
        maven { url = uri("https://repo.huaweicloud.com/repository/maven/") }
        maven { url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") }
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenLocal()  // local m2 cache holds Robolectric android-all jars (mirror workaround)
        // Huawei/Tencent Maven Central mirrors first: maven.org 429s from this network.
        maven { url = uri("https://repo.huaweicloud.com/repository/maven/") }
        maven { url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") }
        google()
        mavenCentral()
    }
}
rootProject.name = "SpaceDeck"
include(":app")
