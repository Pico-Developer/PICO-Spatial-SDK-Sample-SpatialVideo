/*
 * Copyright 2025 - 2026 PICO. All rights reserved.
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
package com.pico.spatial.sample.spatialvideo.data

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pico.spatial.core.ecs.video.CypressMediaPlayer
import com.pico.spatial.core.ecs.video.CypressMediaPlayerCallback
import com.pico.spatial.core.ecs.video.CypressMediaPlayerErrorCode

class PlaybackManager {
    var player = CypressMediaPlayer()
    var state by mutableStateOf(PlaybackState.INIT)
    var duration by mutableLongStateOf(1L)
    var hasFirstFrameRendered by mutableStateOf(false)
    var loadFailureReason by mutableStateOf<LoadFailureReason?>(null)

    // Set when playback finished through the error channel (observed on the Windows
    // emulator host, where end-of-stream is reported via onError instead of
    // onCompleted). In that case the native pipeline is torn down, so play()/seekTo()
    // no-op and replaying requires rebuilding the player via reset() + prepareAsync().
    // A clean onCompleted leaves the pipeline alive, so this stays false and replay is
    // a plain play(). Internal control state, never observed by the UI.
    private var completedViaError = false

    // The current data source, kept so a completed-via-error replay can re-prepare it.
    private var videoPath: String? = null

    // Last requested volume, re-applied after a re-prepare so replay keeps the user's
    // level instead of snapping back to the default.
    private var lastVolume = PLAYBACK_INIT_VOLUME

    // Replay intent deferred until onPrepared() completes on the re-prepare path.
    private var pendingSeekMs: Long? = null
    private var pendingAutoPlay = false

    private val callBack =
        object : CypressMediaPlayerCallback {
            override fun onPrepared() {
                if (state != PlaybackState.PREPARING) {
                    Log.i(PLAYBACK_TAG, "Ignoring onPrepared because current state is $state")
                    return
                }
                loadFailureReason = null
                duration = player.getDuration().takeIf { it > 0 } ?: 1L
                Log.i(PLAYBACK_TAG, "onPrepared Event triggered, duration: $duration")

                // Apply any replay intent deferred from the re-prepare path (see rePrepare()).
                // seekTo()/play() are safe inside onPrepared(); only reset() is forbidden here.
                val seekMs = pendingSeekMs
                val autoPlay = pendingAutoPlay
                pendingSeekMs = null
                pendingAutoPlay = false
                if (seekMs != null) {
                    player.seekTo(seekMs)
                }
                if (autoPlay) {
                    player.play()
                    state = PlaybackState.PLAYING
                } else {
                    state = PlaybackState.READY
                }
            }

            override fun onStarted() {
                Log.i(PLAYBACK_TAG, "onStarted Event triggered")
            }

            override fun onPaused() {
                Log.i(PLAYBACK_TAG, "onPaused Event triggered")
            }

            override fun onStopped() {
                Log.i(PLAYBACK_TAG, "onStopped Event triggered")
            }

            override fun onCompleted() {
                // End-of-stream is only meaningful from an active-playback state. A stray or
                // duplicated callback in any other state is ignored instead of forcing an
                // inconsistent transition. A clean onCompleted leaves the native pipeline alive,
                // so replay is a plain seek-and-play (completedViaError stays false).
                if (state != PlaybackState.PLAYING && state != PlaybackState.PAUSED) {
                    Log.i(PLAYBACK_TAG, "Ignoring onCompleted because current state is $state")
                    return
                }
                completedViaError = false
                state = PlaybackState.COMPLETED
                Log.i(PLAYBACK_TAG, "onCompleted Event triggered, current state: $state")
            }

            override fun onSeekToCompleted() {
                Log.i(PLAYBACK_TAG, "onSeekToCompleted Event triggered, current state: $state")
            }

            override fun onVideoSizeChanged(width: Int, height: Int) {
                Log.i(PLAYBACK_TAG, "onVideoSizeChanged triggered, width: $width, height: $height")
            }

            override fun onError(error: CypressMediaPlayerErrorCode) {
                if (loadFailureReason == LoadFailureReason.TIMEOUT) {
                    Log.i(PLAYBACK_TAG, "Ignoring onError after timeout, error: $error")
                    return
                }
                when (state) {
                    // A genuine load failure: the source never became playable. This also covers
                    // a re-prepare (replay) whose network fetch fails, so drop any deferred replay
                    // intent to keep the ERROR state self-consistent.
                    PlaybackState.PREPARING -> {
                        state = PlaybackState.ERROR
                        loadFailureReason = LoadFailureReason.GENERIC
                        pendingSeekMs = null
                        pendingAutoPlay = false
                        Log.i(PLAYBACK_TAG, "onError while preparing, treated as load failure: $error")
                    }
                    // Some media backends (observed on the Windows emulator host) report
                    // end-of-stream via onError instead of onCompleted. Once playback has
                    // started, treat such an error as completion so the state machine reaches
                    // COMPLETED, the play/pause button resets, and no misleading "failed to
                    // load" panel is shown. Unlike a clean onCompleted, this error tears down
                    // the native pipeline, so completedViaError forces play()/seekTo() to
                    // rebuild the player before replaying.
                    PlaybackState.PLAYING,
                    PlaybackState.PAUSED -> {
                        completedViaError = true
                        state = PlaybackState.COMPLETED
                        Log.i(PLAYBACK_TAG, "onError after playback started, treated as completion: $error")
                    }
                    // INIT / READY / COMPLETED / ERROR: nothing meaningful to do (e.g. a late
                    // error after reset() or after the video already finished). Ignore to
                    // avoid churn.
                    else -> Log.i(PLAYBACK_TAG, "Ignoring onError in state $state, error: $error")
                }
            }
        }

    fun setup(videoPath: String) {
        this.videoPath = videoPath
        state = PlaybackState.PREPARING
        duration = 1L
        hasFirstFrameRendered = false
        loadFailureReason = null
        completedViaError = false
        pendingSeekMs = null
        pendingAutoPlay = false
        player.registerCypressMediaPlayerCallback(callBack)
        player.setDataSource(videoPath)
        player.prepareAsync()
        player.setVolume(lastVolume)
    }

    fun updateCurrentTime(): Long {
        val currentPosition = player.getCurrentPosition()
        if (!hasFirstFrameRendered && state == PlaybackState.PLAYING && currentPosition > 0L) {
            hasFirstFrameRendered = true
        }
        return currentPosition
    }

    fun play() {
        when (state) {
            // Normal start from a freshly prepared or scrubbed-to position.
            PlaybackState.READY -> {
                player.play()
                state = PlaybackState.PLAYING
            }
            // Replay after end-of-stream.
            PlaybackState.COMPLETED -> {
                if (completedViaError) {
                    // Windows path: the native pipeline was torn down by the error, so
                    // play()/seekTo() would no-op. Rebuild it and auto-play from the start.
                    rePrepare(seekMs = 0L, autoPlay = true)
                } else {
                    // Clean path: the pipeline is alive but parked at the end. Rewind and play.
                    player.seekTo(0L)
                    player.play()
                    state = PlaybackState.PLAYING
                }
            }
            else -> {}
        }
    }

    fun pause() {
        if (state != PlaybackState.PLAYING) {
            return
        }
        player.pause()
        state = PlaybackState.PAUSED
    }

    fun resume() {
        if (state != PlaybackState.PAUSED) {
            return
        }
        player.resume()
        state = PlaybackState.PLAYING
    }

    fun seekTo(ms: Long) {
        when {
            // Scrubbing after a completed-via-error playback hits a dead pipeline: rebuild it,
            // land on the requested position during onPrepared(), and stay paused so the user
            // decides when to resume.
            state == PlaybackState.COMPLETED && completedViaError -> {
                rePrepare(seekMs = ms, autoPlay = false)
            }
            // A re-prepare is already in flight (its seek slider stays enabled because content
            // was shown earlier this session). The native player is mid-prepareAsync(), so
            // redirect the scrub into the deferred intent instead of seeking a half-built
            // pipeline; onPrepared() will land on this latest position.
            state == PlaybackState.PREPARING -> {
                pendingSeekMs = ms
            }
            else -> {
                player.seekTo(ms)
                // Scrubbing away from the end on a live pipeline leaves the video parked at the
                // new position; move to READY so the next play() starts from there instead of
                // the COMPLETED branch replaying from 0.
                if (state == PlaybackState.COMPLETED) {
                    state = PlaybackState.READY
                }
            }
        }
    }

    fun setVolume(volume: Float) {
        lastVolume = volume
        player.setVolume(volume)
    }

    fun getVolume(): Float {
        return player.getVolume()
    }

    fun markLoadTimeout() {
        if (state != PlaybackState.PREPARING) {
            return
        }
        state = PlaybackState.ERROR
        loadFailureReason = LoadFailureReason.TIMEOUT
        Log.i(PLAYBACK_TAG, "Video loading timed out")
    }

    // Rebuilds the native pipeline after a completed-via-error playback (Windows path) and
    // records the replay intent to apply once onPrepared() fires. reset() is used instead of
    // a fresh player so the existing callback registration and rendering binding are kept.
    // Must not run inside a media callback (reset() forbids that); it is only reached from
    // user-driven play()/seekTo().
    private fun rePrepare(seekMs: Long, autoPlay: Boolean) {
        val path = videoPath ?: return
        completedViaError = false
        loadFailureReason = null
        // hasFirstFrameRendered is intentionally NOT reset: content was already shown this
        // session, so seek/immersive stay enabled across the replay instead of flickering off.
        pendingSeekMs = seekMs
        pendingAutoPlay = autoPlay
        state = PlaybackState.PREPARING
        player.reset()
        player.setDataSource(path)
        player.prepareAsync()
        player.setVolume(lastVolume)
        Log.i(PLAYBACK_TAG, "rePrepare after error-completion, seekMs=$seekMs autoPlay=$autoPlay")
    }

    fun reset() {
        player.apply {
            unregisterCypressMediaPlayerCallback()
            close()
        }
        state = PlaybackState.INIT
        duration = 1L
        hasFirstFrameRendered = false
        loadFailureReason = null
        completedViaError = false
        pendingSeekMs = null
        pendingAutoPlay = false
    }

    companion object {
        private const val PLAYBACK_TAG = "PlaybackManager"
        // Playback settings
        const val PLAYBACK_UNIT_TIME = 50L // in ms
        const val PLAYBACK_INIT_VOLUME = 0.5f
        val PLAYBACK_VOLUME_RANGE = 0.0f..1.0f
    }
}

enum class LoadFailureReason {
    GENERIC,
    TIMEOUT,
}
