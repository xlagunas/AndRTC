package cat.xlagunas.viv.navigation

/** The screens that `VivScreen` can draw. */
sealed interface Route {
    /** Blank, until the first destination is known. */
    data object Start : Route

    data object Login : Route

    data object Registration : Route

    /** "Choose your username", for a Google user without an account. */
    data object SocialRegistration : Route

    data object Notifications : Route

    data object Contacts : Route

    data object Profile : Route
}
