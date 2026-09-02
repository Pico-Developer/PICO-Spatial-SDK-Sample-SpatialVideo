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
package com.pico.spatial.sample.spatialvideo.ui

import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.sample.spatialvideo.data.LoadFailureReason
import com.pico.spatial.sample.spatialvideo.data.PlaybackManager
import com.pico.spatial.sample.spatialvideo.data.PlaybackManager.Companion.PLAYBACK_UNIT_TIME
import com.pico.spatial.sample.spatialvideo.data.PlaybackState
import com.pico.spatial.sample.spatialvideo.ecs.VideoEntityAssembler
import com.pico.spatial.sample.spatialvideo.ecs.VideoEntityConfig
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.PhysicalLengthConverter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class VideoViewModel : ViewModel() {
    private val manager = PlaybackManager()

    private val _videoState = MutableStateFlow(manager.state)
    val videoState: StateFlow<PlaybackState> = _videoState.asStateFlow()

    private val _hasFirstFrameRendered = MutableStateFlow(manager.hasFirstFrameRendered)
    val hasFirstFrameRendered: StateFlow<Boolean> = _hasFirstFrameRendered.asStateFlow()

    private val _duration = MutableStateFlow(manager.duration)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _loadFailureReason = MutableStateFlow(manager.loadFailureReason)
    val loadFailureReason: StateFlow<LoadFailureReason?> = _loadFailureReason.asStateFlow()

    private val _playbackTime = MutableStateFlow(0L)
    private val _isSeeking = MutableStateFlow(false)
    private val _seekingPosition = MutableStateFlow(0f)

    val videoProgress: StateFlow<Float> =
        combine(_playbackTime, _isSeeking, _seekingPosition) {
                playbackTime,
                isSeekingProgress,
                seekingPosition ->
                if (isSeekingProgress) seekingPosition else playbackTime.toFloat()
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = 0f
            )

    val videoPanel = Entity()
    val videoSphere = Entity()

    private var hasInitialized = false
    private var loadTimeoutJob: Job? = null

    init {
        viewModelScope.launch {
            snapshotFlow {
                    Quadruple(
                        manager.state,
                        manager.hasFirstFrameRendered,
                        manager.duration,
                        manager.loadFailureReason,
                    )
                }
                .collectLatest { (state, hasFirstFrameRendered, duration, loadFailureReason) ->
                    _videoState.value = state
                    _hasFirstFrameRendered.value = hasFirstFrameRendered
                    _duration.value = duration
                    _loadFailureReason.value = loadFailureReason
                }
        }

        viewModelScope.launch {
            videoState.collectLatest { state ->
                // Arm the load timeout on every entry into PREPARING (initial load and the
                // error-completion replay re-prepare), cancel it otherwise. Keeping this in one
                // place means no PREPARING path can hang the spinner without a timeout.
                if (state == PlaybackState.PREPARING) {
                    startLoadTimeout()
                } else {
                    cancelLoadTimeout()
                }
                if (state == PlaybackState.PLAYING) {
                    while (isActive) {
                        _playbackTime.value = getCurrentTime()
                        delay(PLAYBACK_UNIT_TIME)

                        if (hasCompleted()) {
                            break
                        }
                    }
                }
            }
        }
    }

    fun setVideoProgress(ms: Long, dragging: Boolean) {
        _playbackTime.update { ms }
        _seekingPosition.update { ms.toFloat() }
        _isSeeking.update { dragging }

        if (!dragging) {
            manager.seekTo(ms)
        }
    }

    suspend fun initialize(converter: PhysicalLengthConverter) {
        if (hasInitialized) {
            return
        }
        hasInitialized = true
        manager.setup(VIDEO_URL)
        // The load timeout is armed by the videoState collector whenever state becomes
        // PREPARING (setup() just did that), so it is not re-armed here.
        VideoEntityAssembler.assembleVideoPanel(
            videoPanel,
            manager.player,
            converter.dpToLength(VideoEntityConfig.PANEL_WIDTH, LengthUnit.Meters),
            converter.dpToLength(VideoEntityConfig.PANEL_HEIGHT, LengthUnit.Meters),
        )
        VideoEntityAssembler.assembleVideoSphere(videoSphere, manager.player)
        videoSphere.enabled = false
    }

    fun onPlayPauseClicked() {
        when (manager.state) {
            PlaybackState.READY -> manager.play()
            PlaybackState.PLAYING -> manager.pause()
            PlaybackState.PAUSED -> manager.resume()
            // Replay from the end. play() handles the rewind (clean) or re-prepare (error) path.
            PlaybackState.COMPLETED -> manager.play()
            else -> {}
        }
    }

    private fun getCurrentTime() = manager.updateCurrentTime()

    private fun hasCompleted() = manager.state == PlaybackState.COMPLETED

    fun setVolume(volume: Float) = manager.setVolume(volume)

    fun getVolume(): Float = manager.getVolume()

    fun reset() {
        cancelLoadTimeout()
        manager.reset()
    }

    fun toggleFullSpace(isFullSpace: Boolean) {
        if (isFullSpace && !manager.hasFirstFrameRendered) {
            return
        }
        videoSphere.enabled = isFullSpace
        videoPanel.enabled = !isFullSpace
    }

    fun pause() {
        manager.pause()
    }

    override fun onCleared() {
        super.onCleared()
        reset()
    }

    private fun startLoadTimeout() {
        cancelLoadTimeout()
        loadTimeoutJob =
            viewModelScope.launch {
                delay(VIDEO_LOAD_TIMEOUT_MS)
                manager.markLoadTimeout()
            }
    }

    private fun cancelLoadTimeout() {
        loadTimeoutJob?.cancel()
        loadTimeoutJob = null
    }

    private companion object {
        private const val VIDEO_LOAD_TIMEOUT_MS = 20_000L

        // Use this downscaled version when running on the Emulator for smoother playback. Emulator
        // may struggle with very high-resolution videos; prefer lower resolutions to avoid stutter
        // or crashes.
        const val VIDEO_URL =
            "https://lf-devtools.picoxr.com/obj/spatial-toolbox/examples/cave_4096x2048_sbs.mp4"

        // Use this if you are running the app on a physical device
        // const val VIDEO_URL =
        // "https://lf-devtools.picoxr.com/obj/spatial-toolbox/examples/cave_8192x4096_sbs.mp4"
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
)
