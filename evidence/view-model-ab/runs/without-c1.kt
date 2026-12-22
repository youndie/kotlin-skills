package portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn

/** State of the portfolio screen; the Compose screen collects [uiState]. */
class PortfolioViewModel(private val repository: PortfolioRepository) : ViewModel() {

    private data class Data(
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

    // Outlives the collection below, so that restarting it does not blank the screen.
    private var data = Data()

    // Each source has its own catch: one failing must not stop the other.
    private val holdingsChanges: Flow<(Data) -> Data> = repository.observeHoldings()
        .map { holdings -> { old: Data -> old.copy(holdings = holdings, holdingsError = null) } }
        .catch { emit { it.copy(holdingsError = "Couldn't load your holdings") } }

    private val priceChanges: Flow<(Data) -> Data> = repository.observePrices()
        .map { prices -> { old: Data -> old.copy(prices = prices, pricesError = null) } }
        .catch { emit { it.copy(pricesError = "Couldn't update prices") } }

    val uiState: StateFlow<PortfolioUiState> = merge(holdingsChanges, priceChanges)
        .map { change ->
            data = change(data)
            data.toUiState()
        }
        // The timeout keeps the socket open across a configuration change.
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PortfolioUiState())
}
