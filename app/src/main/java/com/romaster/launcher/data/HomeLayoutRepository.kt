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

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class HomeLayoutRepository(context: Context) {

    private val prefs = context.getSharedPreferences("romaster_home", Context.MODE_PRIVATE)

    fun saveItems(items: List<HomeItem>) {
        val array = JSONArray()
        for (item in items) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("packageName", item.packageName)
                put("activityName", item.activityName)
                put("label", item.label)
                put("screen", item.screen)
                put("cellX", item.cellX)
                put("cellY", item.cellY)
                put("spanX", item.spanX)
                put("spanY", item.spanY)
                put("isDock", item.isDock)
                put("isFolder", item.isFolder)
                put("folderName", item.folderName)
                put("isWidget", item.isWidget)
                put("appWidgetId", item.appWidgetId)
                put("isWidgetStack", item.isWidgetStack)
                put("stackSwipeVertical", item.stackSwipeVertical)
                put("stackCurrentPage", item.stackCurrentPage)
                put("stackTransition", item.stackTransition)
                put("isGifWidget", item.isGifWidget)
                put("isClockWidget", item.isClockWidget)
                put("isModularWidget", item.isModularWidget)
                put("isAssembledWidget", item.isAssembledWidget)
                put("assemblyJson", item.assemblyJson)
                put("modularFormula", item.modularFormula)
                put("modularFontPath", item.modularFontPath)
                put("modularColor1", item.modularColor1)
                put("modularColor2", item.modularColor2)
                put("modularGradient", item.modularGradient)
                put("modularTextSizeSp", item.modularTextSizeSp.toDouble())
                put("modularBlendStrength", item.modularBlendStrength.toDouble())
                put("modularBlendCenter", item.modularBlendCenter.toDouble())
                put("modularGradientVertical", item.modularGradientVertical)
                put("modularAlign", item.modularAlign)
                put("isDrawerShortcut", item.isDrawerShortcut)
                put("drawerIconPath", item.drawerIconPath)
                put("drawerClickAnim", item.drawerClickAnim)
                put("gifPath", item.gifPath)
                put("gifFormula", item.gifFormula)
                put("gifAspectMode", item.gifAspectMode)
                put("zOrder", item.zOrder)
                put("freePlacement", item.freePlacement)
                put("freeX", item.freeX.toDouble())
                put("freeY", item.freeY.toDouble())
                put("freeW", item.freeW)
                put("freeH", item.freeH)
                put("reactionsJson", item.reactionsJson)
                put("animTx", item.animTx.toDouble())
                put("animTy", item.animTy.toDouble())
                put("animRot", item.animRot.toDouble())
                put("animScale", item.animScale.toDouble())
                put("animAlpha", item.animAlpha.toDouble())
                put("aboveIcons", item.aboveIcons)
                val members = JSONArray()
                for (m in item.folderMembers) {
                    members.put(JSONObject().apply {
                        put("packageName", m.packageName)
                        put("activityName", m.activityName)
                        put("label", m.label)
                    })
                }
                put("folderMembers", members)
                val stack = JSONArray()
                for (s in item.stackMembers) {
                    stack.put(JSONObject().apply {
                        put("packageName", s.packageName)
                        put("className", s.className)
                        put("appWidgetId", s.appWidgetId)
                    })
                }
                put("stackMembers", stack)
            }
            array.put(obj)
        }
        prefs.edit().putString("home_items", array.toString()).commit()
    }

    fun loadItems(): List<HomeItem> {
        val json = prefs.getString("home_items", null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            val list = mutableListOf<HomeItem>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val members = mutableListOf<FolderMember>()
                val memArr = obj.optJSONArray("folderMembers")
                if (memArr != null) {
                    for (j in 0 until memArr.length()) {
                        val m = memArr.getJSONObject(j)
                        members.add(
                            FolderMember(
                                packageName = m.getString("packageName"),
                                activityName = m.getString("activityName"),
                                label = m.optString("label", "")
                            )
                        )
                    }
                }
                val stackMembers = mutableListOf<StackWidgetMember>()
                val stackArr = obj.optJSONArray("stackMembers")
                if (stackArr != null) {
                    for (j in 0 until stackArr.length()) {
                        val s = stackArr.getJSONObject(j)
                        stackMembers.add(
                            StackWidgetMember(
                                packageName = s.getString("packageName"),
                                className = s.getString("className"),
                                appWidgetId = s.optInt("appWidgetId", -1)
                            )
                        )
                    }
                }
                list.add(
                    HomeItem(
                        id = obj.getString("id"),
                        packageName = obj.optString("packageName", ""),
                        activityName = obj.optString("activityName", ""),
                        label = obj.optString("label", ""),
                        screen = obj.optInt("screen", 0),
                        cellX = obj.optInt("cellX", 0),
                        cellY = obj.optInt("cellY", 0),
                        spanX = obj.optInt("spanX", 1),
                        spanY = obj.optInt("spanY", 1),
                        isDock = obj.optBoolean("isDock", false),
                        isFolder = obj.optBoolean("isFolder", false),
                        folderName = obj.optString("folderName", "Carpeta"),
                        folderMembers = members,
                        isWidget = obj.optBoolean("isWidget", false),
                        appWidgetId = obj.optInt("appWidgetId", -1),
                        isWidgetStack = obj.optBoolean("isWidgetStack", false),
                        stackMembers = stackMembers,
                        stackSwipeVertical = obj.optBoolean("stackSwipeVertical", true),
                        stackCurrentPage = obj.optInt("stackCurrentPage", 0),
                        stackTransition = obj.optString("stackTransition", "simple"),
                        isGifWidget = obj.optBoolean("isGifWidget", false),
                        isClockWidget = obj.optBoolean("isClockWidget", false),
                        isModularWidget = obj.optBoolean("isModularWidget", false),
                        isAssembledWidget = obj.optBoolean("isAssembledWidget", false),
                        assemblyJson = obj.optString("assemblyJson", ""),
                        modularFormula = obj.optString("modularFormula", "\$df(hh:mm)\$"),
                        modularFontPath = obj.optString("modularFontPath", ""),
                        modularColor1 = obj.optInt("modularColor1", 0xFFFFFFFF.toInt()),
                        modularColor2 = obj.optInt("modularColor2", 0xFF00E5FF.toInt()),
                        modularGradient = obj.optBoolean("modularGradient", false),
                        modularTextSizeSp = obj.optDouble("modularTextSizeSp", 28.0).toFloat(),
                        modularBlendStrength = obj.optDouble("modularBlendStrength", 1.0).toFloat()
                            .coerceIn(0f, 1f),
                        modularBlendCenter = obj.optDouble("modularBlendCenter", 0.5).toFloat()
                            .coerceIn(0f, 1f),
                        modularGradientVertical = obj.optBoolean("modularGradientVertical", true),
                        modularAlign = obj.optInt("modularAlign", android.view.Gravity.CENTER),
                        isDrawerShortcut = obj.optBoolean("isDrawerShortcut", false),
                        drawerIconPath = obj.optString("drawerIconPath", ""),
                        drawerClickAnim = obj.optString("drawerClickAnim", ""),
                        gifPath = obj.optString("gifPath", ""),
                        gifFormula = obj.optString("gifFormula", ""),
                        gifAspectMode = obj.optString("gifAspectMode", "fit"),
                        zOrder = obj.optInt("zOrder", 0),
                        freePlacement = obj.optBoolean("freePlacement", false),
                        freeX = obj.optDouble("freeX", 0.0).toFloat(),
                        freeY = obj.optDouble("freeY", 0.0).toFloat(),
                        freeW = obj.optInt("freeW", 0),
                        freeH = obj.optInt("freeH", 0),
                        reactionsJson = obj.optString("reactionsJson", ""),
                        animTx = obj.optDouble("animTx", 0.0).toFloat(),
                        animTy = obj.optDouble("animTy", 0.0).toFloat(),
                        animRot = obj.optDouble("animRot", 0.0).toFloat(),
                        animScale = obj.optDouble("animScale", 1.0).toFloat(),
                        animAlpha = obj.optDouble("animAlpha", 1.0).toFloat(),
                        aboveIcons = obj.optBoolean("aboveIcons", true)
                    )
                )
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }
}
