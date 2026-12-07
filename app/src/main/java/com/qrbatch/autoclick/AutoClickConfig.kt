package com.qrbatch.autoclick

import org.json.JSONObject

data class TapPoint(
    val label: String,
    var x: Float,
    var y: Float,
    val holdMs: Long = 60L,
    val afterDelayMs: Long = 0L
)

data class AutoClickConfig(
    var intervalMs: Long = 2000L,
    var totalCycles: Int = 122,
    var startDelayMs: Long = 3000L,
    var offsetAfterQrMs: Long = 250L,
    var randomJitterPx: Int = 3,
    val points: MutableList<TapPoint> = mutableListOf(
            TapPoint(label = "Nút Xác nhận", x = 568f, y = 1512f, holdMs = 60L, afterDelayMs = 0L)
    )
) {
    companion object {
        @Volatile
        var current: AutoClickConfig = AutoClickConfig()

        fun applyFromJson(jsonText: String, keepLocalPoints: Boolean = false): Boolean {
            return try {
                val obj = JSONObject(jsonText.trim())
                val nextPoints = mutableListOf<TapPoint>()
                if (!keepLocalPoints) {
                    val arr = obj.optJSONArray("p")
                    if (arr != null) {
                        for (idx in 0 until arr.length()) {
                            val tuple = arr.optJSONArray(idx) ?: continue
                            if (tuple.length() >= 2) {
                                nextPoints.add(
                                    TapPoint(
                                        label = "Điểm ${idx + 1}",
                                        x = tuple.optDouble(0, 540.0).toFloat(),
                                        y = tuple.optDouble(1, 1800.0).toFloat(),
                                        holdMs = tuple.optLong(2, 60L).coerceAtLeast(25L),
                                        afterDelayMs = tuple.optLong(3, 0L).coerceAtLeast(0L)
                                    )
                                )
                            }
                        }
                    }
                }
                current = AutoClickConfig(
                    intervalMs = obj.optLong("i", current.intervalMs).coerceAtLeast(200L),
                    totalCycles = obj.optInt("n", current.totalCycles).coerceAtLeast(1),
                    startDelayMs = obj.optLong("s", current.startDelayMs).coerceAtLeast(0L),
                    offsetAfterQrMs = obj.optLong("o", current.offsetAfterQrMs).coerceAtLeast(0L),
                    randomJitterPx = obj.optInt("j", current.randomJitterPx).coerceAtLeast(0),
                    points = if (!keepLocalPoints && nextPoints.isNotEmpty()) nextPoints else current.points
                )
                true
            } catch (_: Exception) {
                false
            }
        }
    }
}
