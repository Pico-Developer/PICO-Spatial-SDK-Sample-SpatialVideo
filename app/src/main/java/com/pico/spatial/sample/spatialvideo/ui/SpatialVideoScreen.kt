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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sample.spatialvideo.R
import com.pico.spatial.sample.spatialvideo.data.LoadFailureReason
import com.pico.spatial.sample.spatialvideo.data.PlaybackState
import com.pico.spatial.sample.spatialvideo.di.VIDEO_SESSION_SCOPE_ID
import com.pico.spatial.ui.design.CircularProgressIndicator
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.Material
import com.pico.spatial.ui.platform.containers.closeStage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.androidx.compose.getKoin

@Composable
fun SpatialVideoScreen() {
    val scope = getKoin().getScope(VIDEO_SESSION_SCOPE_ID)
    val videoViewModel: VideoViewModel = remember(scope) { scope.get<VideoViewModel>() }
    val converter = LocalPhysicalLengthConverter.current
    val videoState by videoViewModel.videoState.collectAsStateWithLifecycle()
    val loadFailureReason by videoViewModel.loadFailureReason.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val showLoadingAttachment =
        videoState == PlaybackState.PREPARING || videoState == PlaybackState.ERROR

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            // Pause video playback when the app is backgrounded via the minimize button,
            // so playback can be resumed when the app is restored.
            if (event == Lifecycle.Event.ON_PAUSE) {
                videoViewModel.pause()
            }
            if (event == Lifecycle.Event.ON_RESUME) {
                coroutineScope.launch(Dispatchers.Main.immediate) {
                    videoViewModel.initialize(converter)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            coroutineScope.launch(Dispatchers.Main.immediate) {
                videoViewModel.toggleFullSpace(false)
                closeStage()
            }
        }
    }

    SpatialView(
        attachments = {
            AttachmentPanel(id = LOADING_ATTACHMENT_ID) {
                VideoLoadingAttachment(videoState, loadFailureReason)
            }
        },
        initial = { content, attachments ->
            content.addEntity(videoViewModel.videoPanel)
            attachments.entity(LOADING_ATTACHMENT_ID)?.apply {
                components[TransformComponent::class.java]?.apply {
                    setPosition(Vector3(0f, -0.01f, 0.018f))
                    scaleBy(1.65f)
                }
                videoViewModel.videoPanel.addChild(this)
            }
        },
        update = { _, attachments ->
            attachments.entity(LOADING_ATTACHMENT_ID)?.enabled = showLoadingAttachment
        }
    )
}

@Composable
private fun VideoLoadingAttachment(
    videoState: PlaybackState,
    loadFailureReason: LoadFailureReason?,
) {
    Box(
        modifier =
            Modifier.width(420.dp)
                .clip(RoundedCornerShape(8.dp))
                .backgroundMaterial(style = Material.Thin)
                .padding(horizontal = 28.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (videoState == PlaybackState.PREPARING) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.width(18.dp))
            }

            Text(
                text =
                    when {
                        videoState == PlaybackState.PREPARING ->
                            stringResource(R.string.loading_video)
                        loadFailureReason == LoadFailureReason.TIMEOUT -> {
                            stringResource(R.string.video_loading_timed_out)
                        }
                        else -> stringResource(R.string.video_failed_to_load)
                    },
                color = PicoTheme.colorScheme.fillPrimary,
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val LOADING_ATTACHMENT_ID = "video_loading_attachment"
