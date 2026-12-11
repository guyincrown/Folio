package com.folio.gallery

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.discord.socialsdk.DiscordSocialSdkInit

/** JNI surface implemented in src/main/cpp/discord_presence.cpp. */
internal object DiscordPresenceNative {
    init { System.loadLibrary("folio_discord") }
    external fun initialize(applicationId: Long): Boolean
    external fun update(details: String, state: String, largeImage: String, largeText: String, startMillis: Long)
    external fun clear()
    external fun runCallbacks()
    external fun lastResult(): Int
    external fun discordInstalled(): Int
    external fun shutdown()
}

/** Things the user does that are worth describing on Discord. Text is written for other people to read. */
enum class PresenceAction(val details: String) {
    Favorite("Updating Favorites"),
    Unfavorite("Updating Favorites"),
    Share("Sharing a Photo"),
    ShareVideo("Sharing a Video"),
    ShareMany("Sharing Photos"),
    Delete("Cleaning Up the Gallery"),
    Restore("Restoring Photos"),
    Search("Searching Photos"),
    ClearSearch("Searching Photos"),
    Sort("Organizing Photos"),
    Filter("Filtering Photos"),
    ViewMode("Adjusting the Grid"),
    Select("Managing Photos"),
    Details("Checking Photo Details"),
    EditTool("Editing a Photo"),
    SaveEdit("Saving an Edited Photo"),
    ResetEdit("Editing a Photo"),
    CreateCollection("Creating a Collection"),
    RenameCollection("Managing Collections"),
    DeleteCollection("Managing Collections"),
    AddToCollection("Managing Collections"),
    RemoveFromCollection("Managing Collections"),
    SearchAlbums("Browsing Albums"),
    SortAlbums("Organizing Albums"),
    Settings("Customizing Folio"),
    Theme("Changing the Theme"),
    FindDuplicates("Finding Duplicates"),
    MoveToPrivate("Private Activity"),
}

/**
 * Single owner of Discord Rich Presence. Screens report *what the user is doing*; this object decides what is
 * shown, keeps private-album activity private, keeps one stable session timer, throttles to Discord's limits
 * (5 updates per 20 s) and retries failed updates. Every native call is guarded so Discord can never crash Folio.
 */
object DiscordPresence {
    private const val TAG = "FolioDiscordPresence"
    // Required to identify the Rich Presence application; image selection is independent of this ID.
    private const val APPLICATION_ID = 1580431209153036321L
    /**
     * Large image: the Folio logo hosted in the public GitHub repo guyincrown/folioicon. The SDK accepts a URL here
     * (ActivityAssets::LargeImage is "image identifier or URL"); Discord fetches and proxies it, so no Developer
     * Portal asset or login is needed. raw.githubusercontent.com serves the file itself as image/jpeg.
     */
    const val LARGE_IMAGE_URL = "https://raw.githubusercontent.com/guyincrown/folioicon/main/IMG_20261210_191524.jpg"
    private const val LARGE_TEXT = "Folio"

    private const val MIN_INTERVAL_MS = 4_000L          // 5 updates / 20 s
    private const val ACTION_HOLD_MS = 9_000L            // how long a one-off action stays before the screen activity returns
    private const val BACKGROUND_CLEAR_MS = 60_000L      // keep presence briefly while switching apps
    private const val NEW_SESSION_AFTER_MS = 30 * 60_000L // away this long = a new session timer
    private const val MAX_NAME = 60

    private val main = Handler(Looper.getMainLooper())

    private var initialized = false
    private var enabled = true
    private var showFileNames = true
    private var foreground = false

    /** Epoch millis shown as "elapsed" in Discord. Set once per session, never on ordinary updates. */
    private var sessionStart = 0L
    private var backgroundedAt = 0L

    private var base = Line("Exploring Folio", "Opening the gallery")
    private var action: Line? = null
    private var actionUntil = 0L
    private var privateMode = false

    private var lastSent: Line? = null
    private var lastSentAt = 0L
    private var awaitingResult = false
    private var retryDelay = 5_000L
    private var pendingPublish = false

    private data class Line(val details: String, val state: String)

    private val publishRunnable = Runnable { pendingPublish = false; publishNow() }
    private val expireAction = Runnable { action = null; schedule() }
    private val clearRunnable = Runnable { safe { DiscordPresenceNative.clear() }; lastSent = null }
    private val retryRunnable = Runnable { lastSent = null; schedule() }

    // ---- lifecycle -------------------------------------------------------------------------------------------

    fun initialize(activity: Activity) {
        try {
            DiscordSocialSdkInit.setEngineActivity(activity)
            if (!initialized) initialized = DiscordPresenceNative.initialize(APPLICATION_ID)
            if (sessionStart == 0L) {
                sessionStart = System.currentTimeMillis()
                // First thing friends see when Folio opens.
                action = Line("Exploring Folio", "Opening the gallery")
                actionUntil = SystemClock.uptimeMillis() + 6_000L
                main.postDelayed(expireAction, 6_000L)
            }
            // Binding to the Discord app is asynchronous; send once now and once again shortly after.
            schedule()
            main.postDelayed({ lastSent = null; schedule() }, 2_500L)
        } catch (t: Throwable) {
            initialized = false
            Log.w(TAG, "Discord Rich Presence unavailable; Folio continues normally (${t.javaClass.simpleName})")
        }
    }

    fun onForeground(activity: Activity) {
        foreground = true
        main.removeCallbacks(clearRunnable)
        if (backgroundedAt > 0 && System.currentTimeMillis() - backgroundedAt > NEW_SESSION_AFTER_MS) {
            sessionStart = System.currentTimeMillis()
        }
        backgroundedAt = 0
        safe { DiscordSocialSdkInit.setEngineActivity(activity) }
        lastSent = null
        schedule()
    }

    fun onBackground() {
        foreground = false
        backgroundedAt = System.currentTimeMillis()
        main.removeCallbacks(clearRunnable)
        main.postDelayed(clearRunnable, BACKGROUND_CLEAR_MS)
    }

    /** Called about ten times a second while Folio is resumed. */
    fun pumpCallbacks() {
        if (!initialized) return
        safe { DiscordPresenceNative.runCallbacks() }
        if (awaitingResult) {
            when (safeInt { DiscordPresenceNative.lastResult() }) {
                1 -> { awaitingResult = false; retryDelay = 5_000L }
                2 -> {
                    awaitingResult = false
                    main.removeCallbacks(retryRunnable)
                    main.postDelayed(retryRunnable, retryDelay)
                    retryDelay = (retryDelay * 2).coerceAtMost(60_000L)
                }
            }
        }
    }

    fun shutdown() {
        main.removeCallbacksAndMessages(null)
        if (initialized) safe { DiscordPresenceNative.shutdown() }
        initialized = false
        lastSent = null
    }

    // ---- preferences -----------------------------------------------------------------------------------------

    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        if (!value) {
            main.removeCallbacks(publishRunnable); pendingPublish = false
            if (initialized) safe { DiscordPresenceNative.clear() }
            lastSent = null
        } else schedule()
    }

    fun setShowFileNames(value: Boolean) {
        if (showFileNames == value) return
        showFileNames = value
        schedule()
    }

    // ---- what the user is doing ------------------------------------------------------------------------------

    /** The screen on top. Clears any media-specific line. */
    fun onScreen(route: String?) {
        privateMode = isPrivateRoute(route)
        // The viewer and editor report the exact item themselves through onMedia().
        if (!privateMode && (route?.startsWith("viewer/") == true || route?.startsWith("editor/") == true)) { schedule(); return }
        base = when {
            privateMode -> privateLine()
            route == null || route == "photos" -> Line("Browsing Photos", "In the library")
            route == "albums" -> Line("Browsing Albums", "Looking through folders")
            route.startsWith("album/") -> Line("Browsing an Album", "Looking through a folder")
            route == "videos" -> Line("Browsing Videos", "In the library")
            route == "collections" -> Line("Managing Collections", "Organizing memories")
            route.startsWith("collection/") -> Line("Exploring a Collection", "Organizing memories")
            route == "favorites" -> Line("Viewing Favorites", "Favorite memories")
            route == "search" -> Line("Searching Photos", "Finding a memory")
            route == "settings" -> Line("Customizing Folio", "Settings")
            route == "storage" -> Line("Customizing Folio", "Checking storage")
            route == "privacy" || route == "about" || route == "licenses" -> Line("Customizing Folio", "Reading about Folio")
            route == "trash" -> Line("Managing Photos", "Recently deleted")
            route == "duplicates" -> Line("Organizing Photos", "Finding duplicates")
            else -> Line("Exploring Folio", "In the gallery")
        }
        if (privateMode) action = null
        schedule()
    }

    /** The photo or video currently on screen in the viewer or editor. */
    fun onMedia(name: String?, isVideo: Boolean, editing: Boolean = false, paused: Boolean = false) {
        if (privateMode) { base = privateLine(); schedule(); return }
        val details = when {
            editing && isVideo -> "Editing a Video"
            editing -> "Editing a Photo"
            isVideo -> "Watching a Video"
            else -> "Viewing a Photo"
        }
        val label = displayName(name) ?: if (isVideo) "A video" else "A photo"
        base = Line(details, if (paused && isVideo) "$label · Paused" else label)
        schedule()
    }

    /** A one-off action; shown for a few seconds, then the current screen activity returns. */
    fun track(kind: PresenceAction, subject: String? = null) {
        if (privateMode || kind == PresenceAction.MoveToPrivate) {
            action = privateLine()
        } else {
            val state = displayName(subject) ?: defaultState(kind)
            action = Line(kind.details, state)
        }
        actionUntil = SystemClock.uptimeMillis() + ACTION_HOLD_MS
        main.removeCallbacks(expireAction)
        main.postDelayed(expireAction, ACTION_HOLD_MS)
        schedule()
    }

    /** Counts for multi-select actions, e.g. "3 photos". Never includes names. */
    fun count(n: Int, noun: String = "item"): String = "$n $noun${if (n == 1) "" else "s"}"

    // ---- internals -------------------------------------------------------------------------------------------

    private fun isPrivateRoute(route: String?) = route == "vault" || route?.startsWith("vaultview/") == true

    private fun privateLine() = Line("Private Activity", "In Folio")

    private fun defaultState(kind: PresenceAction) = when (kind) {
        PresenceAction.Favorite -> "Added to favorites"
        PresenceAction.Unfavorite -> "Removed from favorites"
        PresenceAction.Delete -> "Moving to Recently deleted"
        PresenceAction.Restore -> "From Recently deleted"
        PresenceAction.Search -> "Finding a memory"
        PresenceAction.ClearSearch -> "Starting a new search"
        PresenceAction.Sort -> "Changing the order"
        PresenceAction.Filter -> "Narrowing the library"
        PresenceAction.ViewMode -> "Changing the layout"
        PresenceAction.Select -> "Selecting media"
        PresenceAction.EditTool -> "In the Folio editor"
        PresenceAction.SaveEdit -> "Saving a copy"
        PresenceAction.ResetEdit -> "Starting over"
        PresenceAction.CreateCollection, PresenceAction.RenameCollection, PresenceAction.DeleteCollection,
        PresenceAction.AddToCollection, PresenceAction.RemoveFromCollection -> "Organizing memories"
        PresenceAction.Theme -> "Appearance"
        PresenceAction.Settings -> "Settings"
        else -> "In the gallery"
    }

    /** Safe, short filename: no control characters, no paths, ellipsized while keeping the extension. */
    private fun displayName(raw: String?): String? {
        if (!showFileNames || raw.isNullOrBlank()) return null
        val clean = raw.substringAfterLast('/').filter { !it.isISOControl() }.replace(Regex("\\s+"), " ").trim()
        if (clean.length < 2) return null
        if (clean.length <= MAX_NAME) return clean
        val ext = clean.substringAfterLast('.', "").take(5)
        val keep = MAX_NAME - ext.length - 2
        return clean.take(keep).trimEnd() + "…" + if (ext.isNotEmpty()) ".$ext" else ""
    }

    private fun current(): Line {
        if (privateMode) return privateLine()
        val a = action
        return if (a != null && SystemClock.uptimeMillis() < actionUntil) a else base
    }

    /** Coalesces bursts: sends immediately if allowed, otherwise once when the rate window reopens. */
    private fun schedule() {
        if (!initialized || !enabled || !foreground) return
        if (current() == lastSent) return
        if (pendingPublish) return
        val wait = (lastSentAt + MIN_INTERVAL_MS - SystemClock.uptimeMillis()).coerceAtLeast(0L)
        pendingPublish = true
        main.postDelayed(publishRunnable, wait)
    }

    private fun publishNow() {
        if (!initialized || !enabled || !foreground) return
        if (safeInt { DiscordPresenceNative.discordInstalled() } == 0) return // Discord not installed: nothing to do
        val line = current()
        if (line == lastSent) return
        if (sessionStart == 0L) sessionStart = System.currentTimeMillis()
        val ok = safe { DiscordPresenceNative.update(line.details, line.state, LARGE_IMAGE_URL, LARGE_TEXT, sessionStart) }
        if (ok) {
            lastSent = line
            lastSentAt = SystemClock.uptimeMillis()
            awaitingResult = true
        }
    }

    private inline fun safe(block: () -> Unit): Boolean = try { block(); true } catch (t: Throwable) {
        Log.w(TAG, "Discord call failed (${t.javaClass.simpleName})"); false
    }

    private inline fun safeInt(block: () -> Int): Int = try { block() } catch (_: Throwable) { -1 }
}
