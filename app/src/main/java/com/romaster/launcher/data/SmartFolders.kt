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

/**
 * Auto-categorization for drawer Smart Folders (Nova-style).
 * Groups are persisted in [DrawerGroupStore] with [DrawerGroup.smartCategory].
 */
object SmartFolders {

    data class Category(
        val id: String,
        val name: String
    )

    val categories: List<Category> = listOf(
        Category("social", "Social"),
        Category("entertainment", "Entertainment"),
        Category("games", "Games"),
        Category("finance", "Finance"),
        Category("shopping", "Shopping"),
        Category("productivity", "Productivity"),
        Category("travel", "Travel"),
        Category("tools", "Tools"),
        Category("photography", "Photography"),
        Category("communication", "Communication")
    )

    fun categoryFor(packageName: String, label: String): String? {
        val p = packageName.lowercase()
        val l = label.lowercase()

        when {
            p.startsWith("com.whatsapp") || p.startsWith("org.telegram") ||
                p.startsWith("com.facebook.orca") || p.startsWith("com.facebook.mlite") ||
                p.startsWith("com.instagram") || p.startsWith("com.twitter") ||
                p.startsWith("com.zhiliaoapp.musically") || p.startsWith("com.ss.android.ugc.trill") ||
                p.startsWith("com.snapchat") || p.startsWith("com.discord") ||
                p.startsWith("com.reddit") || p.contains("messenger") ||
                p.startsWith("com.linkedin") || p.startsWith("com.pinterest") -> return "social"

            p.startsWith("com.google.android.youtube") || p.startsWith("com.netflix") ||
                p.startsWith("com.spotify") || p.startsWith("com.amazon.avod") ||
                p.startsWith("com.disney") || p.startsWith("com.hulu") ||
                p.startsWith("com.plexapp") || p.startsWith("com.google.android.videos") ||
                p.startsWith("com.google.android.apps.youtube") -> return "entertainment"

            p.contains(".game") || p.startsWith("com.supercell") || p.startsWith("com.king.") ||
                p.startsWith("com.mojang") || p.startsWith("com.roblox") ||
                p.startsWith("com.ea.") || p.startsWith("com.activision") ||
                p.startsWith("com.riotgames") || p.startsWith("com.miHoYo") ||
                p.startsWith("com.mobile.legends") || p.contains("play.games") -> return "games"

            p.startsWith("com.mercadopago") || p.startsWith("com.mercadolibre") ||
                p.contains("bank") || p.contains("wallet") ||
                p.startsWith("com.paypal") || p.startsWith("com.visa") ||
                p.startsWith("com.google.android.apps.wallet") ||
                p.contains("binance") || p.contains("crypto") -> return "finance"

            p.startsWith("com.amazon.mShop") || p.startsWith("com.ebay") ||
                p.startsWith("com.alibaba") || p.startsWith("com.wish") ||
                p.startsWith("com.shopify") || p.startsWith("com.aliexpress") -> return "shopping"

            p.startsWith("com.google.android.apps.docs") || p.startsWith("com.microsoft.office") ||
                p.startsWith("com.microsoft.teams") || p.startsWith("com.slack") ||
                p.startsWith("com.notion") || p.startsWith("com.evernote") ||
                p.startsWith("com.todoist") || p.startsWith("com.google.android.calendar") ||
                p.startsWith("com.google.android.gm") -> return "productivity"

            p.startsWith("com.google.android.apps.maps") || p.startsWith("com.waze") ||
                p.startsWith("com.ubercab") || p.startsWith("com.airbnb") ||
                p.contains("booking") || p.contains("tripadvisor") -> return "travel"

            p.startsWith("com.google.android.apps.photos") || p.startsWith("com.adobe.psmobile") ||
                (p.contains("camera") && !p.contains("camera2.services")) ||
                p.contains("gallery") || p.contains("lightroom") -> return "photography"

            p.startsWith("com.google.android.dialer") || p.startsWith("com.android.dialer") ||
                p.startsWith("com.google.android.apps.messaging") ||
                p.startsWith("com.android.mms") || p.startsWith("com.android.contacts") ||
                p.startsWith("com.google.android.contacts") -> return "communication"

            p.startsWith("com.android.settings") || p.contains("cleaner") ||
                p.contains("filemanager") || p.contains("security") ||
                p.contains("antivirus") || p.contains("vpn") -> return "tools"
        }

        when {
            listOf("whatsapp", "telegram", "instagram", "facebook", "tiktok", "discord", "reddit")
                .any { l.contains(it) } -> return "social"
            listOf("youtube", "netflix", "spotify", "music", "movie", "cine")
                .any { l.contains(it) } -> return "entertainment"
            listOf("game", "juego").any { l.contains(it) } -> return "games"
            listOf("bank", "banco", "wallet", "billetera", "finan")
                .any { l.contains(it) } -> return "finance"
            listOf("shop", "tienda", "market", "compra")
                .any { l.contains(it) } && !l.contains("play store") -> return "shopping"
            listOf("mail", "gmail", "office", "calendar", "agenda", "drive", "docs")
                .any { l.contains(it) } -> return "productivity"
            listOf("map", "uber", "taxi", "viaje", "flight", "hotel")
                .any { l.contains(it) } -> return "travel"
            listOf("photo", "foto", "cámara", "camara", "gallery", "galería")
                .any { l.contains(it) } -> return "photography"
            listOf("teléfono", "telefono", "mensaje", "sms", "contact", "llamar")
                .any { l.contains(it) } -> return "communication"
        }
        return null
    }

    fun buildGroups(apps: List<AppInfo>, minApps: Int = 2): List<Pair<Category, List<AppInfo>>> {
        val buckets = linkedMapOf<String, MutableList<AppInfo>>()
        categories.forEach { buckets[it.id] = mutableListOf() }
        for (app in apps) {
            val cat = categoryFor(app.packageName, app.label) ?: continue
            buckets[cat]?.add(app)
        }
        val byId = categories.associateBy { it.id }
        return buckets.mapNotNull { (id, list) ->
            if (list.size < minApps) null
            else {
                val cat = byId[id] ?: return@mapNotNull null
                cat to list.sortedBy { it.label.lowercase() }
            }
        }
    }

    /**
     * Sync smart groups into the store:
     * - Create missing smart groups for categories with ≥ minApps
     * - Add newly installed matching apps into existing smart groups (even if renamed)
     * - Do NOT remove user-removed apps from a smart group (user customization wins)
     * - When [enabled] is false, remove all smart groups from the store
     */
    fun syncToStore(
        store: DrawerGroupStore,
        apps: List<AppInfo>,
        enabled: Boolean,
        minApps: Int = 2
    ): MutableList<DrawerGroup> {
        val groups = store.load()
        if (!enabled) {
            val filtered = groups.filter { !it.isSmart }.toMutableList()
            store.save(filtered)
            return filtered
        }

        // User-removed apps must stay out of smart auto-fill
        val excluded = store.loadSmartExclusions()
        val byCat = categories.associateBy { it.id }
        val existingSmart = groups.filter { it.isSmart }.associateBy { it.smartCategory!! }

        // Apps currently placed in ANY group (smart or user)
        val alreadyGrouped = groups.flatMap { g ->
            g.members.map { "${it.packageName}/${it.activityName}" }
        }.toMutableSet()

        for (cat in categories) {
            val matching = apps.filter {
                val key = "${it.packageName}/${it.activityName}"
                categoryFor(it.packageName, it.label) == cat.id && key !in excluded
            }
            val existing = existingSmart[cat.id]
            if (existing != null) {
                // Add only apps that match category, aren't excluded, and aren't in any group yet
                for (app in matching) {
                    val key = "${app.packageName}/${app.activityName}"
                    if (key in alreadyGrouped) continue
                    if (existing.members.none { it.packageName == app.packageName && it.activityName == app.activityName }) {
                        existing.members.add(FolderMember(app.packageName, app.activityName, app.label))
                        alreadyGrouped += key
                    }
                }
            } else if (matching.size >= minApps) {
                val g = DrawerGroup(
                    id = "smart:" + cat.id,
                    name = cat.name,
                    members = matching.map {
                        FolderMember(it.packageName, it.activityName, it.label)
                    }.toMutableList(),
                    enabled = true,
                    smartCategory = cat.id
                )
                groups.add(g)
                matching.forEach { alreadyGrouped += "${it.packageName}/${it.activityName}" }
            }
        }

        store.save(groups)
        return groups
    }
}
