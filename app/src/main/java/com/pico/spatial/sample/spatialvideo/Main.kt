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
package com.pico.spatial.sample.spatialvideo

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import com.pico.spatial.sample.spatialvideo.ecs.VideoEntityConfig.PANEL_HEIGHT
import com.pico.spatial.sample.spatialvideo.ecs.VideoEntityConfig.PANEL_WIDTH
import com.pico.spatial.sample.spatialvideo.ui.ImmersiveScene
import com.pico.spatial.sample.spatialvideo.ui.PlaybackToolbar
import com.pico.spatial.sample.spatialvideo.ui.SpatialVideoScreen
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage

fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        DefaultWindowContainer {
            PicoTheme {
                Box(
                    modifier =
                        Modifier.windowConstraints(width = PANEL_WIDTH, height = PANEL_HEIGHT)
                ) {
                    SpatialVideoScreen()
                    PlaybackToolbar()
                }
            }
        }

        Stage(id = STAGE_ID) { PicoTheme { ImmersiveScene() } }
    }

const val STAGE_ID = "IMMERSIVE_SPATIAL_VIDEO"
