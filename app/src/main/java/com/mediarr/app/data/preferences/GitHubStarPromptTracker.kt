package com.mediarr.app.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

internal const val STAR_PROMPT_MIN_LAUNCHES = 5
internal const val STAR_PROMPT_MIN_DAYS_MS = 3L * 24L * 60L * 60L * 1000L
internal const val MEDIARR_GITHUB_URL = "https://github.com/estevanbs/mediarr"

data class GitHubStarPromptState(
    val launchCount: Int = 0,
    val firstSeenAtMs: Long = 0L,
    val completedCoreAction: Boolean = false,
    val dismissedOrStarred: Boolean = false,
)

/**
 * Shows the inline GitHub Star card at most once, only after the user has used
 * the app meaningfully (5+ launches over 3+ days, configured at least one service,
 * and completed at least one real playback, offline download, or request).
 */
internal fun shouldShowGitHubStarPrompt(
    state: GitHubStarPromptState,
    nowMs: Long,
    hasConfiguredService: Boolean,
    hasOfflineDownload: Boolean = false,
): Boolean {
    val hasCoreWin = state.completedCoreAction || hasOfflineDownload
    val elapsedMs = nowMs - state.firstSeenAtMs
    return !state.dismissedOrStarred &&
        hasConfiguredService &&
        hasCoreWin &&
        state.launchCount >= STAR_PROMPT_MIN_LAUNCHES &&
        state.firstSeenAtMs > 0L &&
        elapsedMs >= STAR_PROMPT_MIN_DAYS_MS
}

class GitHubStarPromptTracker(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(readState())
    val state: StateFlow<GitHubStarPromptState> = _state.asStateFlow()

    private fun readState(): GitHubStarPromptState = GitHubStarPromptState(
        launchCount = prefs.getInt(KEY_LAUNCH_COUNT, 0),
        firstSeenAtMs = prefs.getLong(KEY_FIRST_SEEN_AT_MS, 0L),
        completedCoreAction = prefs.getBoolean(KEY_COMPLETED_CORE_ACTION, false),
        dismissedOrStarred = prefs.getBoolean(KEY_DISMISSED_OR_STARRED, false),
    )

    fun recordAppLaunch(nowMs: Long = System.currentTimeMillis()) {
        val current = readState()
        val firstSeen = if (current.firstSeenAtMs > 0L) current.firstSeenAtMs else nowMs
        val nextCount = (current.launchCount + 1).coerceAtLeast(1)
        prefs.edit()
            .putLong(KEY_FIRST_SEEN_AT_MS, firstSeen)
            .putInt(KEY_LAUNCH_COUNT, nextCount)
            .apply()
        _state.value = current.copy(launchCount = nextCount, firstSeenAtMs = firstSeen)
    }

    fun markCoreActionCompleted() {
        val current = _state.value
        if (current.completedCoreAction) return
        prefs.edit().putBoolean(KEY_COMPLETED_CORE_ACTION, true).apply()
        _state.value = current.copy(completedCoreAction = true)
    }

    fun markDismissedOrStarred() {
        val current = _state.value
        if (current.dismissedOrStarred) return
        prefs.edit().putBoolean(KEY_DISMISSED_OR_STARRED, true).apply()
        _state.value = current.copy(dismissedOrStarred = true)
    }

    companion object {
        private const val PREFS_NAME = "mediarr_star_prompt"
        private const val KEY_LAUNCH_COUNT = "launch_count"
        private const val KEY_FIRST_SEEN_AT_MS = "first_seen_at_ms"
        private const val KEY_COMPLETED_CORE_ACTION = "completed_core_action"
        private const val KEY_DISMISSED_OR_STARRED = "dismissed_or_starred"
    }
}
