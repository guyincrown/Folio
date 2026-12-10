package com.folio.gallery

import android.util.Log
import com.discord.socialsdk.DiscordSocialSdkInit

/** Thin Kotlin facade over the official Discord Social SDK native client. */
internal object DiscordPresenceNative {
    init { System.loadLibrary("folio_discord") }
    external fun initialize(applicationId: Long): Boolean
    external fun update(details: String, state: String, largeImage: String)
    external fun clear()
    external fun runCallbacks()
    external fun shutdown()
}

object DiscordPresence {
    private const val TAG = "FolioDiscordPresence"
    private const val APPLICATION_ID = 1580431209153036321L
    private const val IMAGE_KEY = "foliologo"
    @Volatile private var initialized = false
    @Volatile private var enabled = true
    @Volatile private var lastDetails = "Browsing Photos"
    @Volatile private var lastState = "Exploring gallery"
    @Volatile private var lastMediaName: String? = null

    fun initialize(activity: MainActivity) {
        try {
            DiscordSocialSdkInit.setEngineActivity(activity)
            initialized = DiscordPresenceNative.initialize(APPLICATION_ID)
            if (initialized && enabled) publish()
        } catch (t: Throwable) {
            initialized = false
            Log.w(TAG, "Discord Rich Presence unavailable; Folio will continue normally", t)
        }
    }

    fun setEnabled(value: Boolean) {
        enabled = value
        if (!initialized) return
        try { if (value) publish() else DiscordPresenceNative.clear() }
        catch (t: Throwable) { Log.w(TAG, "Could not change Discord presence", t) }
    }

    fun updateForRoute(route: String?) {
        val activity = when {
            route == null || route == "photos" -> "Browsing Photos" to "Exploring gallery"
            route == "albums" || route.startsWith("album/") -> "Viewing Albums" to "Exploring collections"
            route == "collections" || route.startsWith("collection/") -> "Browsing Collections" to "Organizing memories"
            route == "search" -> "Searching Photos" to "Finding a memory"
            route == "settings" || route in setOf("about", "privacy", "licenses", "storage") -> "Customizing Folio" to "Changing preferences"
            route == "editor/{id}" || route.startsWith("editor/") -> "Editing a Photo" to "In Folio Editor"
            route == "viewer/{source}/{id}" || route.startsWith("viewer/") -> "Viewing a Photo" to "Exploring gallery"
            route == "vault" || route.startsWith("vaultview/") -> "Private Activity" to "Private vault"
            route == "videos" -> "Browsing Videos" to "Exploring gallery"
            route == "favorites" -> "Viewing Favorites" to "Your saved memories"
            route == "trash" -> "Managing Photos" to "Recently deleted"
            route == "duplicates" -> "Organizing Photos" to "Finding duplicates"
            else -> "Using Folio" to "Exploring gallery"
        }
        lastDetails = activity.first
        lastState = activity.second
        lastMediaName = null
        if (initialized && enabled) publish()
    }

    /** Updates viewer/editor presence with the currently selected public media filename. */
    fun updateForMedia(route: String?, mediaName: String?, isVideo: Boolean = false) {
        val isPrivate = route == "vault" || route?.startsWith("vaultview/") == true
        if (isPrivate) {
            lastDetails = "Private Activity"
            lastState = "Private vault"
            lastMediaName = null
        } else {
            val editing = route?.startsWith("editor/") == true
            lastDetails = when {
                editing -> "Editing a Photo"
                isVideo -> "Watching a Video"
                else -> "Viewing a Photo"
            }
            lastMediaName = mediaName?.takeIf { it.isNotBlank() }
            lastState = lastMediaName ?: when {
                editing -> "In Folio Editor"
                isVideo -> "Watching gallery videos"
                else -> "Exploring gallery"
            }
        }
        if (initialized && enabled) publish()
    }

    /** Publish a human-readable action while preserving the original session timer. */
    fun trackAction(details: String, state: String) {
        lastDetails = details.take(120)
        lastState = state.take(120)
        if (initialized && enabled) publish()
    }

    private fun publish() {
        try { DiscordPresenceNative.update(lastDetails, lastState, IMAGE_KEY) }
        catch (t: Throwable) { Log.w(TAG, "Presence update failed", t) }
    }

    fun onForeground(activity: MainActivity) {
        try {
            DiscordSocialSdkInit.setEngineActivity(activity)
            if (initialized && enabled) publish()
        } catch (t: Throwable) { Log.w(TAG, "Presence resume failed", t) }
    }

    fun onBackground() {
        if (initialized) try { DiscordPresenceNative.clear() } catch (_: Throwable) { }
    }

    fun pumpCallbacks() {
        if (initialized) try { DiscordPresenceNative.runCallbacks() } catch (_: Throwable) { }
    }

    fun shutdown() {
        if (initialized) try { DiscordPresenceNative.shutdown() } catch (_: Throwable) { }
        initialized = false
    }
}
