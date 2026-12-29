package com.mediarr.app.ui.dashboard

internal sealed interface HomeHubSection {
    data object ForYou : HomeHubSection
    data object Offline : HomeHubSection
    data class Library(val libraryId: String) : HomeHubSection
    data object Favorites : HomeHubSection
    data object Collections : HomeHubSection
    data object JellyfinSignIn : HomeHubSection

    fun toStateKey(): String = when (this) {
        ForYou -> KEY_FOR_YOU
        Offline -> KEY_OFFLINE
        Favorites -> KEY_FAVORITES
        Collections -> KEY_COLLECTIONS
        JellyfinSignIn -> KEY_JELLYFIN_SIGN_IN
        is Library -> "$KEY_LIBRARY_PREFIX$libraryId"
    }

    companion object {
        private const val KEY_FOR_YOU = "for_you"
        private const val KEY_OFFLINE = "offline"
        private const val KEY_FAVORITES = "favorites"
        private const val KEY_COLLECTIONS = "collections"
        private const val KEY_JELLYFIN_SIGN_IN = "jellyfin_sign_in"
        private const val KEY_LIBRARY_PREFIX = "lib:"

        fun fromStateKey(key: String?): HomeHubSection = when {
            key == null || key == KEY_FOR_YOU -> ForYou
            key == KEY_OFFLINE -> Offline
            key == KEY_FAVORITES -> Favorites
            key == KEY_COLLECTIONS -> Collections
            key == KEY_JELLYFIN_SIGN_IN -> JellyfinSignIn
            key.startsWith(KEY_LIBRARY_PREFIX) && key.length > KEY_LIBRARY_PREFIX.length ->
                Library(key.removePrefix(KEY_LIBRARY_PREFIX))
            else -> ForYou
        }
    }
}

internal fun resolveHomeHubActiveSection(
    requested: HomeHubSection,
    available: List<HomeHubSection>,
): HomeHubSection = if (requested in available) requested else HomeHubSection.ForYou

internal fun resolveJellyfinCardTargetSection(
    hasAuth: Boolean,
    firstLibraryId: String?,
): HomeHubSection = when {
    hasAuth && !firstLibraryId.isNullOrBlank() -> HomeHubSection.Library(firstLibraryId)
    hasAuth -> HomeHubSection.Favorites
    else -> HomeHubSection.JellyfinSignIn
}

internal fun shouldShowContextualJellyfinWebUi(
    hasBaseUrl: Boolean,
    activeSection: HomeHubSection,
): Boolean = hasBaseUrl &&
    activeSection != HomeHubSection.ForYou &&
    activeSection != HomeHubSection.Offline
