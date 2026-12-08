package com.qrbatch.autoclick

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import kotlin.random.Random

class AutoClickAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var isRunning = false
    private var completedCycles = 0
    private var currentRunId = ""
    private var onCycleCompletedCallback: ((String, Int, Int) -> Unit)? = null
    private var onStoppedCallback: ((String, Int) -> Unit)? = null

    interface StatusListener {
        fun onProgress(running: Boolean, completed: Int, total: Int)
    }

    companion object {
        private const val PREFS_NAME = "qrbatch_acc_prefs"
        private const val KEY_AUTO_DISABLE_BANKING = "auto_disable_for_banking"

        @Volatile
        var instance: AutoClickAccessibilityService? = null
            private set

        var statusListener: StatusListener? = null

        fun isAutoDisableForBankingEnabled(context: Context): Boolean {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_AUTO_DISABLE_BANKING, true)
        }

        fun setAutoDisableForBankingEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_AUTO_DISABLE_BANKING, enabled)
                .apply()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Gesture-only automation; no event snooping needed.
    }

    override fun onInterrupt() {
        stopClicking()
    }

    override fun onDestroy() {
        stopClicking()
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun isClicking(): Boolean = isRunning

    fun getCompletedCycles(): Int = completedCycles

    fun getResumeCycleIndex(totalCycles: Int = AutoClickConfig.current.totalCycles): Int {
        return if (completedCycles in 1 until totalCycles) completedCycles else 0
    }

    fun resetProgress() {
        completedCycles = 0
        notifyListener()
    }

    fun disableServiceSafely(): Boolean {
        stopClicking(notifyStopCallback = true)
        return try {
            if (instance === this) instance = null
            disableSelf()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun startClicking(
        runId: String = "run_${System.currentTimeMillis()}",
        startFromCycle: Int = 0,
        initialDelayOverrideMs: Long? = null,
        onCycleCompleted: ((String, Int, Int) -> Unit)? = null,
        onStopped: ((String, Int) -> Unit)? = null
    ) {
        val cfg = AutoClickConfig.current
        if (cfg.points.isEmpty()) return

        stopClicking(notifyStopCallback = false)
        currentRunId = runId
        onCycleCompletedCallback = onCycleCompleted
        onStoppedCallback = onStopped
        isRunning = true
        completedCycles = if (startFromCycle in 0 until cfg.totalCycles) startFromCycle else 0
        notifyListener()

        val initialWait = (initialDelayOverrideMs ?: (cfg.startDelayMs + cfg.offsetAfterQrMs))
            .coerceAtLeast(0L)
        handler.postDelayed({ runCycle() }, initialWait)
    }

    fun stopClicking(notifyStopCallback: Boolean = true) {
        val wasRunning = isRunning
        val finishedRunId = currentRunId
        val finishedCycles = completedCycles
        val stopCb = onStoppedCallback

        isRunning = false
        handler.removeCallbacksAndMessages(null)
        onCycleCompletedCallback = null
        onStoppedCallback = null
        notifyListener()

        if (notifyStopCallback && wasRunning && finishedRunId.isNotBlank()) {
            handler.post {
                stopCb?.invoke(finishedRunId, finishedCycles)
            }
        }
    }

    private fun runCycle() {
        if (!isRunning) return
        val cfg = AutoClickConfig.current
        if (completedCycles >= cfg.totalCycles) {
            stopClicking()
            return
        }

        val cycleStartMs = System.currentTimeMillis()
        executePointSequence(cfg, 0, cycleStartMs)
    }

    private fun executePointSequence(
        cfg: AutoClickConfig,
        pointIdx: Int,
        cycleStartMs: Long
    ) {
        if (!isRunning) return
        if (pointIdx >= cfg.points.size) {
            completedCycles++
            notifyListener()
            if (completedCycles >= cfg.totalCycles) {
                stopClicking()
                return
            }
            val nextStepIndex = completedCycles
            val activeRunId = currentRunId
            val totalCyclesNow = cfg.totalCycles
            onCycleCompletedCallback?.invoke(activeRunId, nextStepIndex, totalCyclesNow)

            val elapsed = System.currentTimeMillis() - cycleStartMs
            val waitRemaining = (cfg.intervalMs - elapsed).coerceAtLeast(120L)
            handler.postDelayed({ runCycle() }, waitRemaining)
            return
        }

        val pt = cfg.points[pointIdx]
        val jitter = cfg.randomJitterPx
        val dx = if (jitter > 0) Random.nextInt(-jitter, jitter + 1) else 0
        val dy = if (jitter > 0) Random.nextInt(-jitter, jitter + 1) else 0
        val targetX = (pt.x + dx).coerceAtLeast(1f)
        val targetY = (pt.y + dy).coerceAtLeast(1f)

        performTap(targetX, targetY, pt.holdMs) {
            if (!isRunning) return@performTap
            handler.postDelayed(
                { executePointSequence(cfg, pointIdx + 1, cycleStartMs) },
                pt.afterDelayMs
            )
        }
    }

    private fun performTap(x: Float, y: Float, holdMs: Long, onDone: () -> Unit) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, holdMs.coerceAtLeast(25L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val dispatched = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    onDone()
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    onDone()
                }
            },
            null
        )

        if (!dispatched) {
            onDone()
        }
    }

    private fun notifyListener() {
        val total = AutoClickConfig.current.totalCycles
        handler.post {
            statusListener?.onProgress(isRunning, completedCycles, total)
        }
    }
}
