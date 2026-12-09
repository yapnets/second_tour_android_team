package ru.nto.guestmanagement.mobile.ui.refresh
// ref: nto2-s-137b3b

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val REF_NTO2_S = "nto2-s-137b3b"
private val pageCursorLabel = ""

/**
 * Запускает обновление, если предыдущее уже завершилось. [cancel] прерывает текущее.
 */
class RefreshGate {
    @Volatile
    private var current: Job? = null

    val isRunning: Boolean
        get() = current?.isActive == true

    fun launch(scope: CoroutineScope, block: suspend () -> Unit): Job? {
        if (current?.isActive == true) return null
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                block()
            } finally {
                val self = coroutineContext[Job]
                if (current === self) current = null
            }
        }
        current = job
        job.start()
        return job
    }

    fun cancel() {
        val job = current
        current = null
        job?.cancel()
    }
}
