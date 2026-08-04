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
package com.pico.spatial.sample.spatialvideo.ecs

import androidx.compose.ui.unit.dp
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.VideoPlayerComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MaterialCullingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.ShaderGraphMaterial
import com.pico.spatial.core.ecs.resource.VideoMaterial
import com.pico.spatial.core.ecs.video.CypressMediaPlayer
import com.pico.spatial.core.ecs.video.VideoDimensionMode
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sample.spatialvideo.data.VideoEffectManager

/** Configuration constants for video entities. */
object VideoEntityConfig {
    const val M_PI = 3.141592f
    const val ASPECT_RATIO = 2f
    val PANEL_WIDTH = 2640.dp
    val PANEL_HEIGHT = 1485.dp
    const val PANEL_CORNER_RADIUS = 0.02f
    const val PANEL_Z = -0.25f

    const val SPHERE_OFFSET_Y = 1.65f
    const val SPHERE_OFFSET_X = 0.03f
    const val SPHERE_OFFSET_Z = -2f
}

/** Assembler for configuring entities with video components and behaviors. */
object VideoEntityAssembler {

    /** Configures this [Entity] as a planar video panel. */
    suspend fun assembleVideoPanel(
        entity: Entity,
        player: CypressMediaPlayer,
        panelWidth: Float,
        panelHeight: Float,
    ) {
        val mesh =
            MeshResource.createVideoPanel(
                panelWidth,
                panelHeight,
                VideoEntityConfig.PANEL_CORNER_RADIUS
            )
        val material = createVideoMaterial(VideoEffectManager.getPortalEffectMaterial().await())
        entity.components.set(VideoPlayerComponent(player, mesh, material))
        entity.components[TransformComponent::class.java]?.apply {
            setPosition(Vector3(0f, 0f, VideoEntityConfig.PANEL_Z))
        }
    }

    /** Configures this [Entity] as an immersive video sphere. */
    suspend fun assembleVideoSphere(entity: Entity, player: CypressMediaPlayer) {
        val mesh = VideoEffectManager.getVideoSphereMesh().await()
        val material =
            VideoMaterial(
                BlendingMode.OPAQUE,
                VideoDimensionMode.SIDE_BY_SIDE,
                MaterialCullingMode.FRONT,
                Color4.BLACK,
            )
        entity.components.set(VideoPlayerComponent(player, mesh, material))
        entity.components[TransformComponent::class.java]?.apply {
            setPosition(
                Vector3(
                    VideoEntityConfig.SPHERE_OFFSET_X,
                    VideoEntityConfig.SPHERE_OFFSET_Y,
                    VideoEntityConfig.SPHERE_OFFSET_Z
                )
            )
            setEulerAngles(EulerAngles(0f, 90f, 0f))
        }
    }

    private fun createVideoMaterial(customMaterial: ShaderGraphMaterial): VideoMaterial {
        val videoMaterial =
            VideoMaterial(
                BlendingMode.OPAQUE,
                VideoDimensionMode.SIDE_BY_SIDE,
                MaterialCullingMode.BACK,
                Color4.BLACK,
            )
        if (customMaterial.valid) {
            val sweep = 2f * VideoEntityConfig.M_PI
            val originSphereRadius = 50.0f
            customMaterial.setParameter("sweep", sweep)
            customMaterial.setParameter("sphereRadius", originSphereRadius)
            customMaterial.setParameter("sphereOrigin", Vector3(0F, 0F, 0F))
            customMaterial.setParameter("minFOV", 30f)
            customMaterial.setParameter("maxFOV", 90.0f)
            customMaterial.setParameter("distanceScale", 2f)
            customMaterial.setParameter("rotateOffset", 0.5f)
            customMaterial.setParameter("aspect", VideoEntityConfig.ASPECT_RATIO)
        }
        videoMaterial.attachShaderGraphMaterial(customMaterial)
        return videoMaterial
    }
}
