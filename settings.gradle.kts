// Optional pre-fetched local Maven repo (used in sandboxes where Java has
// no network access). On a normal machine it does not exist and the
// regular google()/mavenCentral() repositories below are used.
pluginManagement {
    repositories {
        if (file("../toolchain/local-maven").exists()) maven { url = uri(file("../toolchain/local-maven")) }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        if (file("../toolchain/local-maven").exists()) maven { url = uri(file("../toolchain/local-maven")) }
        google()
        mavenCentral()
    }
}
rootProject.name = "FindYourSelf"
include(":app")
