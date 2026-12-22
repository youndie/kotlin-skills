package portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** State of the portfolio screen; the Compose screen collects [uiState]. */
class PortfolioViewModel(private val repository: PortfolioRepository) : ViewModel() {
    // The last data received outlives the subscriptions, so restarting them does not blank the screen.
    private val holdings = MutableStateFlow<List<Holding>?>(null)
    private val prices = MutableStateFlow<Map<String, Double>>(emptyMap())
    private val error = MutableStateFlow<String?>(null)

    /** Emits nothing: it only keeps the sources collected while [uiState] has a subscriber. */
    private val sources = flow<Nothing> {
        error.value = null // Every source is about to be tried again.
        coroutineScope {
            launch {
                repository.observeHoldings()
                    .reportingAs("Couldn't load your holdings")
                    .collect { holdings.value = it }
            }
            launch {
                repository.observePrices()
                    .reportingAs("Couldn't update prices")
                    .collect { prices.value = it }
            }
        }
    }

    val uiState: StateFlow<PortfolioUiState> =
        merge(sources, combine(holdings, prices, error, ::toUiState))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PortfolioUiState())

    /** A failed source sets [error] and completes; the other one carries on. */
    private fun <T> Flow<T>.reportingAs(message: String): Flow<T> = catch { error.value = message }

    private fun toUiState(holdings: List<Holding>?, prices: Map<String, Double>, error: String?) =
        PortfolioUiState(
            rows = holdings.orEmpty().map { holding ->
                PortfolioUiState.Row(
                    ticker = holding.ticker,
                    shares = holding.shares,
                    value = prices[holding.ticker]?.let { it * holding.shares },
                )
            },
            loading = holdings == null && error == null,
            error = error,
        )
}
