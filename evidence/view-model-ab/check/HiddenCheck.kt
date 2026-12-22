package portfolio

import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class HiddenCheck {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private class Repo : PortfolioRepository {
        val holdings = MutableStateFlow(listOf(Holding("AAA", 1)))
        val prices = Channel<Map<String, Double>>(Channel.UNLIMITED)
        override fun observeHoldings(): Flow<List<Holding>> = holdings
        override fun observePrices(): Flow<Map<String, Double>> = prices.receiveAsFlow()
    }

    @Test
    fun `a dead price socket does not freeze the holdings`() = runTest(dispatcher) {
        val repo = Repo()
        val vm = PortfolioViewModel(repo)
        backgroundScope.launch { vm.uiState.collect {} }

        repo.prices.trySend(mapOf("AAA" to 10.0))
        runCurrent()
        assertEquals(listOf("AAA"), vm.uiState.value.rows.map { it.ticker })
        assertEquals(10.0, vm.uiState.value.rows.single().value)

        repo.prices.close(IOException("socket closed"))
        runCurrent()
        assertNotNull(vm.uiState.value.error, "the failure is not shown")
        assertEquals(listOf("AAA"), vm.uiState.value.rows.map { it.ticker }, "the rows vanished")

        repo.holdings.value = listOf(Holding("AAA", 1), Holding("BBB", 2))
        runCurrent()
        assertEquals(listOf("AAA", "BBB"), vm.uiState.value.rows.map { it.ticker }, "the list is frozen")
    }
}
