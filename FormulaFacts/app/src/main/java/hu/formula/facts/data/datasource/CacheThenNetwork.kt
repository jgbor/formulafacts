package hu.formula.facts.data.datasource

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import timber.log.Timber

/**
 * Emits the stored data first, then the downloaded data if it differs. Without a connection or on
 * a failed download the stored data is the only value.
 */
fun <T> cacheThenNetwork(
    isOnline: suspend () -> Boolean,
    local: suspend () -> T,
    network: suspend () -> T,
    save: suspend (T) -> Unit,
    // False if the stored data may be only a part, which then serves as a fallback only.
    showStoredFirst: Boolean = true,
): Flow<T> = flow {
    val cached = attempt { local() }
    if (!isOnline()) {
        emit(cached.getOrThrow())
        return@flow
    }

    // Nothing stored is not worth showing while the download is still running.
    val value = cached.getOrNull()
    val shown = showStoredFirst && value != null && !(value is Collection<*> && value.isEmpty())
    if (shown) emit(cached.getOrThrow())

    val fresh = attempt { network() }.getOrElse {
        Timber.e(it, "Network call failed: ${it.message}")
        if (!shown) emit(cached.getOrThrow())
        return@flow
    }
    // A failed save must not discard the downloaded data.
    attempt { save(fresh) }.onFailure { Timber.e(it, "Caching failed: ${it.message}") }
    if (!shown || fresh != value) emit(fresh)
}

private suspend fun <T> attempt(block: suspend () -> T): Result<T> =
    runCatching { block() }.onFailure { if (it is CancellationException) throw it }
