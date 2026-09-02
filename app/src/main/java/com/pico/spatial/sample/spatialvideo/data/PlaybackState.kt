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

enum class PlaybackState(val value: Int) {
    INIT(0),
    PREPARING(1),
    READY(2),
    PLAYING(3),
    PAUSED(4),
    ERROR(5),
    // Playback ran to the end of the stream. Distinct from READY so the UI can tell
    // "prepared, sitting at position 0" apart from "finished, parked at end", and so
    // the play/pause button can offer replay without being confused for a fresh start.
    COMPLETED(6),
}
