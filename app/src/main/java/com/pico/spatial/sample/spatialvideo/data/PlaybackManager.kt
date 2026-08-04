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

    private val callBack =
        object : CypressMediaPlayerCallback {
            override fun onPrepared() {
                if (state != PlaybackState.PREPARING) {
                    Log.i(PLAYBACK_TAG, "Ignoring onPrepared because current state is $state")
                    return
                }
                loadFailureReason = null
                state = PlaybackState.READY
                duration = player.getDuration().takeIf { it > 0 } ?: 1L
                Log.i(PLAYBACK_TAG, "onPrepared Event triggered, duration: $duration")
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
                state = PlaybackState.READY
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
                state = PlaybackState.ERROR
                loadFailureReason = LoadFailureReason.GENERIC
                Log.i(PLAYBACK_TAG, "onError happened triggered, error: $error")
            }
        }

    fun setup(videoPath: String) {
        state = PlaybackState.PREPARING
        duration = 1L
        hasFirstFrameRendered = false
        loadFailureReason = null
        player.registerCypressMediaPlayerCallback(callBack)
        player.setDataSource(videoPath)
        player.prepareAsync()
        player.setVolume(PLAYBACK_INIT_VOLUME)
    }

    fun updateCurrentTime(): Long {
        val currentPosition = player.getCurrentPosition()
        if (!hasFirstFrameRendered && state == PlaybackState.PLAYING && currentPosition > 0L) {
            hasFirstFrameRendered = true
        }
        return currentPosition
    }

    fun play() {
        if (state != PlaybackState.READY) {
            return
        }
        player.play()
        state = PlaybackState.PLAYING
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
        player.seekTo(ms)
    }

    fun setVolume(volume: Float) {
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

    fun reset() {
        player.apply {
            unregisterCypressMediaPlayerCallback()
            close()
        }
        state = PlaybackState.INIT
        duration = 1L
        hasFirstFrameRendered = false
        loadFailureReason = null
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
