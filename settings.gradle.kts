// O Maven Central responde 429 para executores do GitHub Actions com frequência.
// O repositório espelho do Google entrega os mesmos artefatos. O mavenCentral() fica como alternativa.
pluginManagement {
    repositories {
        google()
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
    }
}

rootProject.name = "TcgPokemonCollection"

include(":app", ":core")
