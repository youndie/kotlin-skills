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
    /** What the sources have delivered so far; outlives restarts of their collection. */
    private data class Snapshot(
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

    private var snapshot = Snapshot()

    // Each source is caught on its own, so that a failure of one leaves the other running.
    private val holdingsChanges = repository.observeHoldings()
        .map { holdings -> change { copy(holdings = holdings, holdingsError = null) } }
        .catch { emit(change { copy(holdingsError = "Couldn't load your holdings") }) }

    private val pricesChanges = repository.observePrices()
        .map { prices -> change { copy(prices = prices, pricesError = null) } }
        .catch { emit(change { copy(pricesError = "Couldn't update prices") }) }

    // Collected only while the screen is observing, so the price socket is not held open otherwise.
    val uiState: StateFlow<PortfolioUiState> = merge(holdingsChanges, pricesChanges)
        .map { change ->
            snapshot = snapshot.change()
            snapshot.toUiState()
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PortfolioUiState())

    private fun change(block: Snapshot.() -> Snapshot) = block
}
