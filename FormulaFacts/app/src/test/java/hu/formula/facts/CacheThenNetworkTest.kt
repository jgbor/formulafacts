package hu.formula.facts

import hu.formula.facts.data.datasource.cacheThenNetwork
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class CacheThenNetworkTest {
    private fun load(
        cached: List<Int>,
        showStoredFirst: Boolean = true,
        network: suspend () -> List<Int>,
    ) = runBlocking {
        cacheThenNetwork(
            isOnline = { true },
            local = { cached },
            network = network,
            save = {},
            showStoredFirst = showStoredFirst,
        ).toList()
    }

    @Test
    fun storedDataComesFirstAndIsUpdatedOnlyIfDifferent() {
        assertEquals(listOf(listOf(1), listOf(2)), load(listOf(1)) { listOf(2) })
        assertEquals(listOf(listOf(1)), load(listOf(1)) { listOf(1) })
        assertEquals(listOf(listOf(2)), load(emptyList()) { listOf(2) })
    }

    @Test
    fun partialStoredDataIsOnlyAFallback() {
        assertEquals(listOf(listOf(1, 2)), load(listOf(1), showStoredFirst = false) { listOf(1, 2) })
        assertEquals(listOf(listOf(1)), load(listOf(1), showStoredFirst = false) { throw IOException() })
    }

    @Test
    fun failedDownloadKeepsStoredData() {
        assertEquals(listOf(listOf(1)), load(listOf(1)) { throw IOException() })
    }
}
