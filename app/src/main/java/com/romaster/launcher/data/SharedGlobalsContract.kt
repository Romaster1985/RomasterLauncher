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

import android.net.Uri

/**
 * Cross-app contract for shared global bools between
 * Romaster Launcher (host) and Romaster LiveWall Engine (client).
 *
 * Transport: ContentProvider + ContentObserver (Android 11+ safe).
 * Access: signature-level permission (same signing key only).
 */
object SharedGlobalsContract {

    const val AUTHORITY = "com.romaster.launcher.sharedglobals"
    const val PERMISSION = "com.romaster.permission.SHARED_GLOBALS"

    const val PATH_BOOLS = "bools"
    val CONTENT_URI: Uri = Uri.parse("content://$AUTHORITY/$PATH_BOOLS")

    fun itemUri(name: String): Uri =
        CONTENT_URI.buildUpon().appendPath(name).build()

    object Columns {
        const val NAME = "name"
        const val VALUE = "value"           // 0 | 1
        const val OWNER = "owner"           // launcher | livewall
        const val UPDATED_AT = "updated_at" // epoch ms
    }

    const val OWNER_LAUNCHER = "launcher"
    const val OWNER_LIVEWALL = "livewall"

    const val TYPE_DIR = "vnd.android.cursor.dir/vnd.romaster.globalbool"
    const val TYPE_ITEM = "vnd.android.cursor.item/vnd.romaster.globalbool"
}
