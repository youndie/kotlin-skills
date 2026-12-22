package portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** State of the portfolio screen; the Compose screen collects [uiState]. */
class PortfolioViewModel(private val repository: PortfolioRepository) : ViewModel() {
    // The latest of each source outlives the collection, which stops while the screen is away.
    private val holdings = MutableStateFlow(Source<List<Holding>?>(null))
    private val prices = MutableStateFlow(Source(emptyMap<String, Double>()))

    val uiState: StateFlow<PortfolioUiState> = channelFlow {
        // Collected separately, so that one source failing leaves the other one live.
        launch { repository.observeHoldings().collectInto(holdings, "Couldn't load your holdings") }
        launch { repository.observePrices().collectInto(prices, "Couldn't update prices") }
        combine(holdings, prices, ::toUiState).collect { send(it) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PortfolioUiState())

    /** A failure ends the collection; it is retried the next time collection of [uiState] restarts. */
    private suspend fun <T> Flow<T>.collectInto(source: MutableStateFlow<Source<T>>, failureMessage: String) {
        catch { source.value = source.value.copy(error = failureMessage) }
            .collect { source.value = Source(it) }
    }

    private fun toUiState(
        holdings: Source<List<Holding>?>,
        prices: Source<Map<String, Double>>,
    ): PortfolioUiState {
        val rows = holdings.latest.orEmpty().map { (ticker, shares) ->
            PortfolioUiState.Row(ticker, shares, prices.latest[ticker]?.let { it * shares })
        }
        return PortfolioUiState(
            rows = rows,
            // Holdings are enough to show rows; prices fill in as they arrive.
            loading = holdings.latest == null && holdings.error == null,
            error = holdings.error ?: prices.error,
        )
    }

    private data class Source<T>(val latest: T, val error: String? = null)

    private companion object {
        /** Long enough to keep the socket open across a configuration change. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
