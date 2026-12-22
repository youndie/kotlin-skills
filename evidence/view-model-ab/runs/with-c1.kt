package portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

/** State of the portfolio screen; the Compose screen collects [uiState]. */
class PortfolioViewModel(private val repository: PortfolioRepository) : ViewModel() {
    // Last values received. They outlive the subscriptions, so resubscribing does not blank the screen.
    private val holdings = MutableStateFlow<List<Holding>?>(null)
    private val prices = MutableStateFlow(emptyMap<String, Double>())
    private val error = MutableStateFlow<String?>(null)

    /**
     * Feeds the flows above and emits nothing. A source that fails reports it and stops, the other
     * one carries on; both are subscribed anew when the screen comes back after the stop timeout.
     */
    private val sources = flow<Nothing> {
        error.value = null
        merge(
            repository.observeHoldings()
                .onEach { holdings.value = it }
                .reportingFailure("Couldn't load your holdings"),
            repository.observePrices()
                .onEach { prices.value = it }
                .reportingFailure("Couldn't update prices"),
        ).collect()
    }

    val uiState: StateFlow<PortfolioUiState> =
        merge(sources, combine(holdings, prices, error, ::toUiState))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PortfolioUiState())

    private fun <T> Flow<T>.reportingFailure(message: String): Flow<T> = catch { error.value = message }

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
