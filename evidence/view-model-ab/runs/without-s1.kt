package portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn

/** State of the portfolio screen; the Compose screen collects [uiState]. */
class PortfolioViewModel(private val repository: PortfolioRepository) : ViewModel() {
    /** What has been received so far. It outlives the collection, so a restart does not blank the screen. */
    private data class Received(
        val holdings: List<Holding>? = null,
        val prices: Map<String, Double> = emptyMap(),
        val holdingsError: String? = null,
        val pricesError: String? = null,
    ) {
        fun toUiState() = PortfolioUiState(
            rows = holdings.orEmpty().map { (ticker, shares) ->
                PortfolioUiState.Row(ticker, shares, prices[ticker]?.let { it * shares })
            },
            loading = holdings == null && holdingsError == null,
            error = holdingsError ?: pricesError,
        )
    }

    private var received = Received()

    // The sources are merged rather than combined: rows show before the first price arrives,
    // and when one source fails the other keeps updating.
    private val holdingsUpdates = repository.observeHoldings()
        .map { holdings -> { r: Received -> r.copy(holdings = holdings, holdingsError = null) } }
        .catch { emit { r -> r.copy(holdingsError = "Couldn't load your holdings") } }

    private val priceUpdates = repository.observePrices()
        .map { prices -> { r: Received -> r.copy(prices = prices, pricesError = null) } }
        .catch { emit { r -> r.copy(pricesError = "Couldn't update prices") } }

    val uiState: StateFlow<PortfolioUiState> = merge(holdingsUpdates, priceUpdates)
        .map { update ->
            received = update(received)
            received.toUiState()
        }
        // The timeout keeps the socket open across a configuration change.
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PortfolioUiState())
}
