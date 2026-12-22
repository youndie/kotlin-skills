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
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.updateAndGet

/** State of the portfolio screen; the Compose screen collects [uiState]. */
class PortfolioViewModel(private val repository: PortfolioRepository) : ViewModel() {
    /** What has been received so far. It outlives the subscriptions, which stop while the screen is away. */
    private data class Data(
        val holdings: List<Holding>? = null,
        val prices: Map<String, Double> = emptyMap(),
        val holdingsError: String? = null,
        val pricesError: String? = null,
    )

    private val data = MutableStateFlow(Data())

    val uiState: StateFlow<PortfolioUiState> =
        merge(
            repository.observeHoldings().changes(
                onValue = { copy(holdings = it) },
                onError = { copy(holdingsError = it) },
                message = "Couldn't load your holdings",
            ),
            repository.observePrices().changes(
                onValue = { copy(prices = it) },
                onError = { copy(pricesError = it) },
                message = "Live prices are unavailable",
            ),
        )
            .map { change -> data.updateAndGet(change).toUiState() }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PortfolioUiState())

    /**
     * Turns a source into updates of [Data]. A failure is caught here, per source, so the other one keeps running.
     * Subscribing again clears the source's error, since it is being retried.
     */
    private fun <T> Flow<T>.changes(
        onValue: Data.(T) -> Data,
        onError: Data.(String?) -> Data,
        message: String,
    ): Flow<Data.() -> Data> =
        map<T, Data.() -> Data> { value -> { onValue(value) } }
            .onStart { emit { onError(null) } }
            .catch { emit { onError(message) } }

    private fun Data.toUiState() = PortfolioUiState(
        rows = holdings.orEmpty().map { holding ->
            PortfolioUiState.Row(
                ticker = holding.ticker,
                shares = holding.shares,
                value = prices[holding.ticker]?.let { it * holding.shares },
            )
        },
        // A price failure says nothing about the holdings, which may still be on the way.
        loading = holdings == null && holdingsError == null,
        error = holdingsError ?: pricesError,
    )
}
