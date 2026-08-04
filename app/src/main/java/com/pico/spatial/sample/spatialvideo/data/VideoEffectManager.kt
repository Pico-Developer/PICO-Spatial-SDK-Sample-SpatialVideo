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

import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.ShaderGraphMaterial
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async

object VideoEffectManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var cachedPortalEffectMaterial: Deferred<ShaderGraphMaterial>? = null
    private var cachedVideoSphereMesh: Deferred<MeshResource>? = null

    /**
     * Retrieves the material used for portal visual effect, implemented with Shader Graph within
     * the Spatial Editor.
     */
    fun getPortalEffectMaterial(): Deferred<ShaderGraphMaterial> {
        if (cachedPortalEffectMaterial == null) {
            cachedPortalEffectMaterial = scope.async { loadPortalEffectMaterial() }
        }
        return cachedPortalEffectMaterial!!
    }

    /**
     * Retrieves the mesh resource of video sphere entity, which is a large sphere with correct uv
     * mapping for 360-degree videos.
     */
    fun getVideoSphereMesh(): Deferred<MeshResource> {
        if (cachedVideoSphereMesh == null) {
            cachedVideoSphereMesh = scope.async { loadVideoSphereMesh() }
        }
        return cachedVideoSphereMesh!!
    }

    private suspend fun loadPortalEffectMaterial(): ShaderGraphMaterial {
        val bundle = assetBundle.await()
        return ShaderGraphMaterial.loadFromAssetBundle(
                bundle,
                PORTAL_EFFECT_MATERIAL_PATH,
            )
            .apply { toGlobal() }
    }

    private suspend fun loadVideoSphereMesh(): MeshResource {
        val bundle = assetBundle.await()
        return bundle.loadMeshResource(VIDEO_SPHERE_MESH_PATH).apply { toGlobal() }
    }

    private const val PORTAL_EFFECT_MATERIAL_PATH = "PortalEffect/Root/Cube/PortalEffectMaterial"
    const val VIDEO_SPHERE_MESH_PATH = "VideoSphere/Root/sphere/Sphere/Sphere"
}
