package hu.formula.facts

import hu.formula.facts.data.datasource.cacheThenNetwork
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class CacheThenNetworkTest {
    private fun load(cached: List<Int>, network: suspend () -> List<Int>) = runBlocking {
        cacheThenNetwork(
            isOnline = { true },
            local = { cached },
            network = network,
            save = {},
        ).toList()
    }

    @Test
    fun storedDataComesFirstAndIsUpdatedOnlyIfDifferent() {
        assertEquals(listOf(listOf(1), listOf(2)), load(listOf(1)) { listOf(2) })
        assertEquals(listOf(listOf(1)), load(listOf(1)) { listOf(1) })
        assertEquals(listOf(listOf(2)), load(emptyList()) { listOf(2) })
    }

    @Test
    fun failedDownloadKeepsStoredData() {
        assertEquals(listOf(listOf(1)), load(listOf(1)) { throw IOException() })
    }
}
