package com.romaster.launcher.data

/**
 * Auto-categorization for drawer "Smart Folders" (Nova-style).
 * Categories are virtual groups built from installed apps; not persisted.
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

    /** Returns category id or null if uncategorized. */
    fun categoryFor(packageName: String, label: String): String? {
        val p = packageName.lowercase()
        val l = label.lowercase()

        // Explicit package prefixes / known apps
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
                p.startsWith("com.google.android.apps.youtube") ||
                p.contains("twitch") || p.contains("music") && !p.contains("files") -> return "entertainment"

            p.contains("game") || p.startsWith("com.supercell") || p.startsWith("com.king.") ||
                p.startsWith("com.mojang") || p.startsWith("com.roblox") ||
                p.startsWith("com.ea.") || p.startsWith("com.activision") ||
                p.startsWith("com.riotgames") || p.startsWith("com.miHoYo") ||
                p.startsWith("com.mobile.legends") || p.contains("play.games") -> return "games"

            p.startsWith("com.mercadopago") || p.startsWith("com.mercadolibre") ||
                p.contains("bank") || p.contains("wallet") || p.contains("pay") ||
                p.startsWith("com.paypal") || p.startsWith("com.visa") ||
                p.startsWith("com.google.android.apps.wallet") ||
                p.contains("binance") || p.contains("crypto") -> return "finance"

            p.startsWith("com.amazon.mShop") || p.startsWith("com.ebay") ||
                p.startsWith("com.alibaba") || p.startsWith("com.wish") ||
                p.startsWith("com.shopify") || p.contains("shop") ||
                p.startsWith("com.nike") || p.startsWith("com.aliexpress") -> return "shopping"

            p.startsWith("com.google.android.apps.docs") || p.startsWith("com.microsoft.office") ||
                p.startsWith("com.microsoft.teams") || p.startsWith("com.slack") ||
                p.startsWith("com.notion") || p.startsWith("com.evernote") ||
                p.startsWith("com.todoist") || p.startsWith("com.google.android.calendar") ||
                p.startsWith("com.google.android.gm") || p.contains("office") ||
                p.contains("mail") || p.contains("notes") -> return "productivity"

            p.startsWith("com.google.android.apps.maps") || p.startsWith("com.waze") ||
                p.startsWith("com.ubercab") || p.startsWith("com.airbnb") ||
                p.contains("booking") || p.contains("tripadvisor") ||
                p.contains("maps") || p.contains("travel") || p.contains("flight") -> return "travel"

            p.startsWith("com.google.android.apps.photos") || p.startsWith("com.adobe.psmobile") ||
                p.contains("camera") || p.contains("photo") || p.contains("gallery") ||
                p.contains("lightroom") -> return "photography"

            p.startsWith("com.google.android.dialer") || p.startsWith("com.android.phone") ||
                p.startsWith("com.google.android.apps.messaging") ||
                p.startsWith("com.android.mms") || p.contains("contact") ||
                p.contains("dialer") || p.contains("message") -> return "communication"

            p.startsWith("com.android.settings") || p.contains("cleaner") ||
                p.contains("file") || p.contains("manager") || p.contains("security") ||
                p.contains("antivirus") || p.contains("vpn") || p.contains("tool") -> return "tools"
        }

        // Label fallbacks
        when {
            listOf("whatsapp", "telegram", "instagram", "facebook", "tiktok", "discord", "reddit", "social")
                .any { l.contains(it) } -> return "social"
            listOf("youtube", "netflix", "spotify", "music", "video", "tv", "movie", "cine")
                .any { l.contains(it) } -> return "entertainment"
            listOf("game", "juego", "play")
                .any { l.contains(it) } && !l.contains("play store") -> return "games"
            listOf("bank", "banco", "wallet", "pay", "finan", "bolsa")
                .any { l.contains(it) } -> return "finance"
            listOf("shop", "tienda", "store", "market", "compra")
                .any { l.contains(it) } && !l.contains("play store") -> return "shopping"
            listOf("mail", "doc", "office", "nota", "calendar", "agenda", "drive")
                .any { l.contains(it) } -> return "productivity"
            listOf("map", "uber", "taxi", "viaje", "flight", "hotel")
                .any { l.contains(it) } -> return "travel"
            listOf("photo", "foto", "camera", "cámara", "gallery")
                .any { l.contains(it) } -> return "photography"
            listOf("phone", "teléfono", "message", "mensaje", "sms", "call")
                .any { l.contains(it) } -> return "communication"
        }
        return null
    }

    /**
     * Build folder-like groups from apps. Only categories with at least [minApps] members.
     * Returns list of (category, members).
     */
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
}
