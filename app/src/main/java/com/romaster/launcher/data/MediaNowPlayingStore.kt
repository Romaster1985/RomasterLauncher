/*
 * Copyright 2025-2026 Román Ignacio Romero (Romaster)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.romaster.launcher.data

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.romaster.launcher.ui.RomasterNotificationListener
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Live media info for KLWP/KWGT-style `$mi(...)$` formulas.
 *
 * Cover art is written **once per track** (or when album art URI/bitmap identity
 * changes). Playback progress updates never rewrite the JPEG nor notify UI
 * listeners — that was freezing the launcher while music played.
 *
 * Requires [RomasterNotificationListener] enabled in system Notification access.
 */
object MediaNowPlayingStore {

    data class Snapshot(
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val packageName: String = "",
        val playing: Boolean = false,
        /** Absolute path to cached album art, or blank if none */
        val coverPath: String = "",
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
        /** Stable id for current track + art; UI can skip rebinds when equal */
        val trackKey: String = ""
    )

    @Volatile
    private var snapshot = Snapshot()

    /** Key last used when writing cover_current.jpg (skip rewrite if same). */
    @Volatile
    private var lastCoverWriteKey: String = ""

    /**
     * Single source of truth for $mi(playing)$ / formula triggers.
     * true while the user intends playback (PLAYING + BUFFERING + skip, etc.)
     * and for a grace period after raw pause so inter-track gaps do not kill
     * infinite effects (hue roll) or fire Reset transform spuriously.
     */
    @Volatile
    private var stickyPlaying: Boolean = false
    private var pauseConfirmRunnable: Runnable? = null
    private const val PAUSE_STICKY_MS = 2500L

    /** Notified only when [stickyPlaying] flips (play/pause gate). */
    private val playbackListeners = CopyOnWriteArrayList<() -> Unit>()
    /** Notified when track / cover art identity changes (not play/pause alone). */
    private val coverListeners = CopyOnWriteArrayList<() -> Unit>()
    /** Legacy: both channels. Prefer [addPlaybackListener] / [addCoverListener]. */
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var playbackNotifyScheduled = false
    private var coverNotifyScheduled = false

    private var appContext: Context? = null
    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private var started = false

    private val sessionListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestController(controllers)
        }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            // Track / art change — full refresh
            refreshFromController(activeController, forceCover = true)
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            // Progress ticks constantly while playing — only update playing flag
            refreshPlaybackOnly(activeController, state)
        }
    }

    /** Slow safety net only (metadata callbacks miss on some players). */
    private val pollRunnable = object : Runnable {
        override fun run() {
            try {
                refreshSessions()
            } catch (_: Exception) {}
            if (started) {
                // Fast retry while a track is known but cover not cached yet
                val delay = if (snapshot.trackKey.isNotBlank() && snapshot.coverPath.isBlank()) 1200L else 8000L
                mainHandler.postDelayed(this, delay)
            }
        }
    }

    fun snapshot(): Snapshot = snapshot

    fun addListener(l: () -> Unit) {
        if (!listeners.contains(l)) listeners.add(l)
    }

    fun removeListener(l: () -> Unit) {
        listeners.remove(l)
        playbackListeners.remove(l)
        coverListeners.remove(l)
    }

    /** Only sticky play/pause edges — use for formula triggers / hue recipes. */
    fun addPlaybackListener(l: () -> Unit) {
        if (!playbackListeners.contains(l)) playbackListeners.add(l)
    }

    fun removePlaybackListener(l: () -> Unit) {
        playbackListeners.remove(l)
    }

    /** Only track/cover changes — use for $mi(cover)$ image rebinds. */
    fun addCoverListener(l: () -> Unit) {
        if (!coverListeners.contains(l)) coverListeners.add(l)
    }

    fun removeCoverListener(l: () -> Unit) {
        coverListeners.remove(l)
    }

    /** True when $mi(playing)$ should read as 1. */
    fun isPlaybackActive(): Boolean = stickyPlaying

    fun ensureStarted(context: Context) {
        val app = context.applicationContext
        appContext = app
        if (started) {
            refreshSessions()
            return
        }
        started = true
        try {
            sessionManager = app.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            val cn = ComponentName(app, RomasterNotificationListener::class.java)
            try {
                sessionManager?.addOnActiveSessionsChangedListener(sessionListener, cn)
            } catch (_: SecurityException) {
                // Notification listener not granted yet
            } catch (_: Exception) {}
            refreshSessions()
            mainHandler.postDelayed(pollRunnable, 8000L)
        } catch (_: Exception) {
            started = false
        }
    }

    fun shutdown() {
        started = false
        mainHandler.removeCallbacks(pollRunnable)
        try {
            activeController?.unregisterCallback(controllerCallback)
        } catch (_: Exception) {}
        activeController = null
        try {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionListener)
        } catch (_: Exception) {}
        sessionManager = null
    }

    private fun refreshSessions() {
        val app = appContext ?: return
        val mm = sessionManager
            ?: (app.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager)
                ?.also { sessionManager = it }
            ?: return
        val cn = ComponentName(app, RomasterNotificationListener::class.java)
        val list = try {
            mm.getActiveSessions(cn)
        } catch (_: SecurityException) {
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
        bindBestController(list)
    }

    private fun bindBestController(controllers: List<MediaController>?) {
        val list = controllers.orEmpty()
        val best = list.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: list.firstOrNull {
            it.metadata != null
        } ?: list.firstOrNull()

        if (best?.sessionToken != activeController?.sessionToken) {
            try {
                activeController?.unregisterCallback(controllerCallback)
            } catch (_: Exception) {}
            activeController = best
            try {
                best?.registerCallback(controllerCallback, mainHandler)
            } catch (_: Exception) {}
            refreshFromController(best, forceCover = true)
        } else {
            // Same session: only re-check metadata (not progress)
            refreshFromController(best, forceCover = false)
        }
    }

    /**
     * Lightweight path for progress / play-pause. Never touches cover files.
     * Notifies listeners only when [Snapshot.playing] flips.
     */

    /**
     * Raw session states that mean "user is in an active playback session".
     * BUFFERING / CONNECTING / SKIP* are NOT pause — treating them as pause
     * was killing hue-roll the moment play was pressed.
     */
    private fun isActivePlaybackState(state: Int?): Boolean {
        return when (state) {
            PlaybackState.STATE_PLAYING,
            PlaybackState.STATE_BUFFERING,
            PlaybackState.STATE_CONNECTING,
            PlaybackState.STATE_SKIPPING_TO_NEXT,
            PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
            PlaybackState.STATE_FAST_FORWARDING,
            PlaybackState.STATE_REWINDING -> true
            else -> false
        }
    }

    private fun refreshPlaybackOnly(ctrl: MediaController?, state: PlaybackState?) {
        if (ctrl == null) return
        val playing = isActivePlaybackState(state?.state)
        val pos = state?.position ?: snapshot.positionMs
        val prev = snapshot
        if (playing == prev.playing && pos == prev.positionMs) return
        // Update position silently (for $mi(pos)$ text formulas if any)
        snapshot = prev.copy(playing = playing, positionMs = pos)
        if (playing != prev.playing) {
            onRawPlayingChanged(playing)
            if (playing && prev.coverPath.isBlank()) {
                try { refreshFromController(ctrl, forceCover = true) } catch (_: Exception) {}
            }
        }
    }

    /** Apply sticky-playing debounce; notifies PLAYBACK listeners on gate edge only. */
    private fun onRawPlayingChanged(playing: Boolean) {
        if (playing) {
            pauseConfirmRunnable?.let { mainHandler.removeCallbacks(it) }
            pauseConfirmRunnable = null
            val wasSticky = stickyPlaying
            stickyPlaying = true
            if (!wasSticky) scheduleNotifyPlayback()
        } else {
            // Delay sticky=false so inter-track gaps / buffering do not fire Reset
            if (pauseConfirmRunnable != null) return
            val r = Runnable {
                pauseConfirmRunnable = null
                // Re-check raw flag at deadline; still paused → close the gate
                if (!snapshot.playing && stickyPlaying) {
                    stickyPlaying = false
                    scheduleNotifyPlayback()
                }
            }
            pauseConfirmRunnable = r
            mainHandler.postDelayed(r, PAUSE_STICKY_MS)
        }
    }

    private fun refreshFromController(ctrl: MediaController?, forceCover: Boolean) {
        val app = appContext
        if (ctrl == null || app == null) {
            val empty = Snapshot()
            if (empty.trackKey != snapshot.trackKey || empty.coverPath != snapshot.coverPath || snapshot.playing || stickyPlaying) {
                lastCoverWriteKey = ""
                snapshot = empty
                onRawPlayingChanged(false)
                scheduleNotifyCover()
            }
            return
        }
        val meta = ctrl.metadata
        val state = ctrl.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim().orEmpty()
            .ifBlank {
                meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)?.trim().orEmpty()
            }
        val album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim().orEmpty()
        val pkg = ctrl.packageName.orEmpty()
        val playing = isActivePlaybackState(state?.state)
        val pos = state?.position ?: 0L
        val dur = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L

        val artUri = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: ""
        // trackKey ignores position — only track identity + art source
        val trackKey = listOf(pkg, title, artist, album, artUri).joinToString("|")

        val prev = snapshot
        val trackChanged = trackKey != prev.trackKey

        val coverPath = if (trackChanged || forceCover || prev.coverPath.isBlank()) {
            cacheCoverArt(app, meta, trackKey)
        } else {
            prev.coverPath
        }

        val next = Snapshot(
            title = title,
            artist = artist,
            album = album,
            packageName = pkg,
            playing = playing,
            coverPath = coverPath,
            positionMs = pos,
            durationMs = dur,
            trackKey = trackKey
        )

        // Cover/title identity (never position). Play/pause is a separate channel.
        val coverChanged =
            trackChanged ||
                next.coverPath != prev.coverPath ||
                next.title != prev.title ||
                next.artist != prev.artist
        snapshot = next
        if (next.playing != prev.playing) {
            onRawPlayingChanged(next.playing)
        } else if (next.playing) {
            stickyPlaying = true
            pauseConfirmRunnable?.let { mainHandler.removeCallbacks(it) }
            pauseConfirmRunnable = null
        }
        if (coverChanged) {
            scheduleNotifyCover()
        }
    }

    private fun cacheCoverArt(
        app: Context,
        meta: MediaMetadata?,
        trackKey: String
    ): String {
        if (meta == null) return ""
        // Same track already written → reuse file path, do not re-encode
        if (trackKey.isNotBlank() && trackKey == lastCoverWriteKey) {
            val existing = File(app.cacheDir, "mi_covers/cover_current.jpg")
            if (existing.isFile && existing.length() > 0L) return existing.absolutePath
        }

        val dir = File(app.cacheDir, "mi_covers").apply { mkdirs() }
        val out = File(dir, "cover_current.jpg")

        val bmp = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (bmp != null && !bmp.isRecycled && bmp.width > 1 && bmp.height > 1) {
            return try {
                // Write to temp then rename to avoid partial reads
                val tmp = File(dir, "cover_current.tmp")
                FileOutputStream(tmp).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }
                if (!tmp.renameTo(out)) {
                    tmp.copyTo(out, overwrite = true)
                    tmp.delete()
                }
                lastCoverWriteKey = trackKey
                out.absolutePath
            } catch (_: Exception) {
                ""
            }
        }

        val uriStr = meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ART_URI)
        if (!uriStr.isNullOrBlank()) {
            return try {
                val uri = Uri.parse(uriStr)
                val tmp = File(dir, "cover_current.tmp")
                app.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(tmp).use { output -> input.copyTo(output) }
                }
                if (tmp.isFile && tmp.length() > 0L) {
                    if (!tmp.renameTo(out)) {
                        tmp.copyTo(out, overwrite = true)
                        tmp.delete()
                    }
                    lastCoverWriteKey = trackKey
                    out.absolutePath
                } else {
                    // Fall back to raw URI for ImageView.setImageURI
                    uriStr
                }
            } catch (_: Exception) {
                uriStr
            }
        }
        return ""
    }

    private fun scheduleNotifyPlayback() {
        if (playbackNotifyScheduled) return
        playbackNotifyScheduled = true
        mainHandler.post {
            playbackNotifyScheduled = false
            for (l in playbackListeners) {
                try { l() } catch (_: Exception) {}
            }
            for (l in listeners) {
                try { l() } catch (_: Exception) {}
            }
        }
    }

    private fun scheduleNotifyCover() {
        if (coverNotifyScheduled) return
        coverNotifyScheduled = true
        mainHandler.post {
            coverNotifyScheduled = false
            for (l in coverListeners) {
                try { l() } catch (_: Exception) {}
            }
            for (l in listeners) {
                try { l() } catch (_: Exception) {}
            }
        }
    }

    /** KLWP-compatible field names for `$mi(field)$`. */
    fun field(name: String): String {
        val s = snapshot
        return when (name.lowercase().trim()) {
            "title", "track" -> s.title
            "artist" -> s.artist
            "album" -> s.album
            "package", "pkg" -> s.packageName
            "playing", "state" -> if (stickyPlaying) "1" else "0"
            "cover", "albumart", "art" -> s.coverPath
            "pos", "position" -> s.positionMs.toString()
            "dur", "duration" -> s.durationMs.toString()
            else -> ""
        }
    }
}
