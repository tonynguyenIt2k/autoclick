package com.qrbatch.autoclick

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

data class ProductBarcodeItem(
    val code: String,
    val quantity: Int = 1,
    val name: String = ""
)

data class ScanStepEntry(
    val code: String,
    val rawCode: String,
    val name: String,
    val seq: Int,
    val totalForProduct: Int
)

object BarcodeQueueStore {
    private const val PREFS_NAME = "qrbatch_barcode_queue"
    private const val KEY_ITEMS_JSON = "items_json"
    private const val KEY_ROW_STEP = "row_step"
    private const val KEY_QTY_STEP = "qty_step"
    private const val KEY_REPEAT_BY_QTY = "repeat_by_qty"
    private const val KEY_FORMAT_MODE = "format_mode"
    private const val KEY_DELIMITER = "delimiter"
    private const val KEY_SIGNATURE = "queue_signature"
    private const val KEY_CURSOR = "cursor_index"
    private const val KEY_FIRE_INTERVAL_MS = "fire_interval_ms"
    private const val KEY_SUBMIT_MODE = "submit_mode"
    private const val KEY_THEME_MODE = "kb_theme_mode"

    const val SUBMIT_ENTER = "enter"
    const val SUBMIT_ACTION = "action"
    const val SUBMIT_NEWLINE = "newline"
    const val SUBMIT_NONE = "none"

    const val THEME_SYSTEM = "system"
    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"

    fun saveSyncedItems(
        context: Context,
        items: List<ProductBarcodeItem>,
        rowStep: Int = 1,
        qtyStep: Int = 1,
        repeatByQuantity: Boolean = true,
        formatMode: String = "code_only",
        delimiter: String = "|"
    ) {
        val arr = JSONArray()
        items.forEach { item ->
            val cleanCode = item.code.trim()
            if (cleanCode.isNotEmpty()) {
                arr.put(
                    JSONObject().apply {
                        put("c", cleanCode)
                        put("q", item.quantity.coerceAtLeast(1))
                        if (item.name.isNotBlank()) {
                            put("n", item.name.trim())
                        }
                    }
                )
            }
        }
        val safeRowStep = rowStep.coerceAtLeast(1)
        val safeQtyStep = qtyStep.coerceAtLeast(1)
        val safeFormat = formatMode.ifBlank { "code_only" }
        val safeDelimiter = delimiter.ifEmpty { "|" }
        val jsonStr = arr.toString()
        val newSig = "$safeRowStep|$safeQtyStep|$repeatByQuantity|$safeFormat|$safeDelimiter|$jsonStr".hashCode().toString()

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevSig = prefs.getString(KEY_SIGNATURE, "").orEmpty()
        val editor = prefs.edit()
            .putString(KEY_ITEMS_JSON, jsonStr)
            .putInt(KEY_ROW_STEP, safeRowStep)
            .putInt(KEY_QTY_STEP, safeQtyStep)
            .putBoolean(KEY_REPEAT_BY_QTY, repeatByQuantity)
            .putString(KEY_FORMAT_MODE, safeFormat)
            .putString(KEY_DELIMITER, safeDelimiter)
            .putString(KEY_SIGNATURE, newSig)

        if (prevSig != newSig) {
            editor.putInt(KEY_CURSOR, 0)
        }
        editor.apply()
    }

    fun clearQueue(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_ITEMS_JSON)
            .remove(KEY_SIGNATURE)
            .putInt(KEY_CURSOR, 0)
            .apply()
    }

    fun hasSavedQueue(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ITEMS_JSON, "").orEmpty()
        return raw.startsWith("[") && raw.length > 2
    }

    fun getProductCount(context: Context): Int {
        return loadRawItems(context).size
    }

    fun loadRawItems(context: Context): List<ProductBarcodeItem> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ITEMS_JSON, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ProductBarcodeItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val code = obj.optString("c", "").trim()
                if (code.isEmpty()) continue
                val qty = obj.optInt("q", 1).coerceAtLeast(1)
                val name = obj.optString("n", "").trim()
                list.add(ProductBarcodeItem(code = code, quantity = qty, name = name))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadExpandedQueue(context: Context): List<ScanStepEntry> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val items = loadRawItems(context)
        if (items.isEmpty()) return emptyList()

        val rowStep = prefs.getInt(KEY_ROW_STEP, 1).coerceAtLeast(1)
        val qtyStep = prefs.getInt(KEY_QTY_STEP, 1).coerceAtLeast(1)
        val repeatByQty = prefs.getBoolean(KEY_REPEAT_BY_QTY, true)
        val formatMode = prefs.getString(KEY_FORMAT_MODE, "code_only").orEmpty().ifBlank { "code_only" }
        val delimiter = prefs.getString(KEY_DELIMITER, "|").orEmpty().ifEmpty { "|" }

        val out = mutableListOf<ScanStepEntry>()
        var idx = 0
        while (idx < items.size) {
            val item = items[idx]
            val ticks = if (repeatByQty) {
                ceil(item.quantity.toDouble() / qtyStep.toDouble()).toInt().coerceAtLeast(1)
            } else {
                1
            }
            for (t in 0 until ticks) {
                val seq = t + 1
                val formatted = when (formatMode) {
                    "code_qty" -> "${item.code}$delimiter${item.quantity}"
                    "code_seq" -> "${item.code}$delimiter$seq/$ticks"
                    else -> item.code
                }
                out.add(
                    ScanStepEntry(
                        code = formatted,
                        rawCode = item.code,
                        name = item.name,
                        seq = seq,
                        totalForProduct = ticks
                    )
                )
            }
            idx += rowStep
        }
        return out
    }

    fun getCursor(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_CURSOR, 0).coerceAtLeast(0)
    }

    fun setCursor(context: Context, index: Int) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_CURSOR, index.coerceAtLeast(0))
            .apply()
    }

    fun getFireIntervalMs(context: Context): Long {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_FIRE_INTERVAL_MS, 1000L).coerceIn(150L, 10000L)
    }

    fun setFireIntervalMs(context: Context, ms: Long) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_FIRE_INTERVAL_MS, ms.coerceIn(150L, 10000L))
            .apply()
    }

    fun getSubmitMode(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return when (prefs.getString(KEY_SUBMIT_MODE, SUBMIT_ENTER)) {
            SUBMIT_ACTION -> SUBMIT_ACTION
            SUBMIT_NEWLINE -> SUBMIT_NEWLINE
            SUBMIT_NONE -> SUBMIT_NONE
            else -> SUBMIT_ENTER
        }
    }

    fun setSubmitMode(context: Context, mode: String) {
        val safe = when (mode) {
            SUBMIT_ACTION -> SUBMIT_ACTION
            SUBMIT_NEWLINE -> SUBMIT_NEWLINE
            SUBMIT_NONE -> SUBMIT_NONE
            else -> SUBMIT_ENTER
        }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SUBMIT_MODE, safe)
            .apply()
    }

    fun toggleEnterEnabled(context: Context): String {
        val next = if (getSubmitMode(context) == SUBMIT_NONE) SUBMIT_ENTER else SUBMIT_NONE
        setSubmitMode(context, next)
        return next
    }

    fun cycleSubmitMode(context: Context): String {
        val next = when (getSubmitMode(context)) {
            SUBMIT_ENTER -> SUBMIT_ACTION
            SUBMIT_ACTION -> SUBMIT_NEWLINE
            SUBMIT_NEWLINE -> SUBMIT_NONE
            else -> SUBMIT_ENTER
        }
        setSubmitMode(context, next)
        return next
    }

    fun getThemeMode(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return when (prefs.getString(KEY_THEME_MODE, THEME_SYSTEM)) {
            THEME_LIGHT -> THEME_LIGHT
            THEME_DARK -> THEME_DARK
            else -> THEME_SYSTEM
        }
    }

    fun setThemeMode(context: Context, mode: String) {
        val safe = when (mode) {
            THEME_LIGHT -> THEME_LIGHT
            THEME_DARK -> THEME_DARK
            else -> THEME_SYSTEM
        }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME_MODE, safe)
            .apply()
    }

    fun cycleThemeMode(context: Context): String {
        val next = when (getThemeMode(context)) {
            THEME_SYSTEM -> THEME_LIGHT
            THEME_LIGHT -> THEME_DARK
            else -> THEME_SYSTEM
        }
        setThemeMode(context, next)
        return next
    }
}
