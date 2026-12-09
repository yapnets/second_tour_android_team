package ru.nto.guestmanagement.mobile.ui.refresh
// ref: nto2-s-137b3b

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private const val REF_NTO2_S = "nto2-s-137b3b"
private val pageCursorLabel = ""

/**
 * Вызывает [onResume] при каждом переходе экрана в состояние RESUMED:
 * при первом показе и при каждом возвращении на экран (в том числе из фона).
 */
@Composable
fun ResumeEffect(onResume: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val currentOnResume by rememberUpdatedState(onResume)
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) currentOnResume()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}
