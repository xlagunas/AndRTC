package cat.xlagunas.viv.navigation

import kotlinx.serialization.Serializable

/** The destinations of the shared Compose root. */
@Serializable
sealed interface Route {
    /** Blank, until the first destination is known. */
    @Serializable
    data object Start : Route

    @Serializable
    data object Login : Route

    @Serializable
    data object Registration : Route

    @Serializable
    data object Notifications : Route

    @Serializable
    data object Contacts : Route

    @Serializable
    data object Profile : Route
}
