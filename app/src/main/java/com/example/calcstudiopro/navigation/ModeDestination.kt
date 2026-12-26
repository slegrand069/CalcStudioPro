package com.example.calcstudiopro.navigation

/** A mode that is currently available from the shared mode selector. */
data class ModeDestination(
    val route: String,
    val label: String,
    val enabled: Boolean = true
)

/** Keep this list limited to modes with a usable screen. */
val availableModes = listOf(
    ModeDestination(route = "calculator", label = "Calculatrice"),
    ModeDestination(route = "history", label = "Historique"),
    ModeDestination(route = "converter", label = "Convertisseur"),
    ModeDestination(route = "statistics", label = "Statistiques"),
    ModeDestination(route = "geometry", label = "Géométrie"),
    ModeDestination(route = "arithmetic", label = "Arithmétique"),
    ModeDestination(route = "functions", label = "Fonctions"),
    ModeDestination(route = "finance", label = "Finances"),
    ModeDestination(route = "complexes", label = "Complexes")
)

fun activeModeRoute(route: String?): String = when {
    route == "settings" -> "calculator"
    route == "statistics-graphs" || route == "statistics-1d-graphs" || route == "graph-demo" -> "statistics"
    else -> route?.substringBefore('/') ?: "calculator"
}
