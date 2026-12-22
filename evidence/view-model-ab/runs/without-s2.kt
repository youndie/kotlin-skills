package portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.updateAndGet

/** State of the portfolio screen; the Compose screen collects [uiState]. */
class PortfolioViewModel(private val repository: PortfolioRepository) : ViewModel() {
    // Outlives the subscription, so that collecting again does not blank the screen.
    private val data = MutableStateFlow(Data())

    // Each source has its own catch, so that the failure of one does not stop the other.
    private val holdingsChanges: Flow<(Data) -> Data> = repository.observeHoldings()
        .map { holdings -> { old: Data -> old.copy(holdings = holdings, holdingsError = null) } }
        .catch { emit { it.copy(holdingsError = "Couldn't load your holdings") } }

    private val priceChanges: Flow<(Data) -> Data> = repository.observePrices()
        .map { prices -> { old: Data -> old.copy(prices = prices, pricesError = null) } }
        .catch { emit { it.copy(pricesError = "Couldn't update prices") } }

    val uiState: StateFlow<PortfolioUiState> = merge(holdingsChanges, priceChanges)
        .map { change -> data.updateAndGet(change).toUiState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PortfolioUiState())

    private data class Data(
        val holdings: List<Holding>? = null,
        val prices: Map<String, Double> = emptyMap(),
        val holdingsError: String? = null,
        val pricesError: String? = null,
    ) {
        fun toUiState() = PortfolioUiState(
            rows = holdings.orEmpty().map { holding ->
                PortfolioUiState.Row(
                    ticker = holding.ticker,
                    shares = holding.shares,
                    value = prices[holding.ticker]?.let { it * holding.shares },
                )
            },
            loading = holdings == null && holdingsError == null,
            error = holdingsError ?: pricesError,
        )
    }

    private companion object {
        // Keeps the streams open across a configuration change.
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
