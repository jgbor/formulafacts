package hu.formula.facts.data.util

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Turns a failed load into null, so screens can show that there is no data. */
fun <T> Flow<T>.orNull(): Flow<T?> = map<T, T?> { it }.catch { emit(null) }
