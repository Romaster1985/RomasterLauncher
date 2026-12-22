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
import com.romaster.launcher.formula.FormulaEngine

/**
 * Evaluates [TriggerKind.FORMULA] expressions for rising-edge reaction triggers.
 *
 * Multi-line formulas are AND-combined: every non-blank line must be truthy.
 * A single line may still use full FormulaEngine syntax (`$mi(playing)$`,
 * `$si(locked)$`, `$bi(charging)$`, …).
 */
object FormulaTriggerEval {

    fun isTruthy(context: Context, formula: String): Boolean {
        val lines = formula.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.isEmpty()) return false
        for (line in lines) {
            if (!lineTruthy(context, line)) return false
        }
        return true
    }

    private fun lineTruthy(context: Context, line: String): Boolean {
        val raw = try {
            FormulaEngine.evaluate(line, context).trim()
        } catch (_: Exception) {
            return false
        }
        if (raw.isEmpty()) return false
        val lower = raw.lowercase()
        if (lower == "1" || lower == "true" || lower == "yes" || lower == "on") return true
        if (lower == "0" || lower == "false" || lower == "no" || lower == "off") return false
        raw.toDoubleOrNull()?.let { return it != 0.0 }
        // Non-empty non-numeric string (e.g. title) counts as true
        return raw.isNotBlank()
    }
}
