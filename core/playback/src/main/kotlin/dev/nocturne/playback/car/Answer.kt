package dev.nocturne.playback.car

import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** [work] as the kind of promise Media3 wants. */
@Suppress("TooGenericExceptionCaught") // whatever goes wrong is the caller's to be told of
internal fun <T> CoroutineScope.answer(work: suspend () -> T): ListenableFuture<T> {
    val answer = SettableFuture.create<T>()
    launch {
        try {
            answer.set(work())
        } catch (e: Exception) {
            answer.setException(e)
        }
    }
    return answer
}
