package portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

/** State of the portfolio screen; the Compose screen collects [uiState]. */
class PortfolioViewModel(private val repository: PortfolioRepository) : ViewModel() {
    /** What the sources have delivered so far; [holdings] is null until the first emission. */
    private data class Data(
        val holdings: List<Holding>? = null,
        val prices: Map<String, Double> = emptyMap(),
        val error: String? = null,
    )

    // Outlives the collection: the sources restart when the screen returns, and until they
    // deliver again (or if they fail) the last holdings and prices have to stay.
    private var data = Data()

    val uiState: StateFlow<PortfolioUiState> =
        merge(
            repository.observeHoldings().changes("Couldn't load your holdings") { copy(holdings = it) },
            repository.observePrices().changes("Couldn't get live prices") { copy(prices = it) },
        )
            // A restart subscribes to both sources again, so an earlier failure no longer applies.
            .onStart { emit { copy(error = null) } }
            .map { change ->
                data = data.change()
                data.toUiState()
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PortfolioUiState())

    /** A failure ends this source only; the other one keeps updating the screen. */
    private fun <T> Flow<T>.changes(errorMessage: String, apply: Data.(T) -> Data): Flow<Data.() -> Data> =
        map<T, Data.() -> Data> { value -> { apply(value) } }
            .catch { emit { copy(error = errorMessage) } }

    private fun Data.toUiState() = PortfolioUiState(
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
