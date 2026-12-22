package portfolio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

/** State of the portfolio screen; the Compose screen collects [uiState]. */
class PortfolioViewModel(private val repository: PortfolioRepository) : ViewModel() {
    // Outlive the collection, which stops while the screen is away, so that a restart
    // (or a failure right after it) does not blank what was already shown.
    private var lastHoldings: List<Holding>? = null
    private var lastPrices: Map<String, Double> = emptyMap()

    val uiState: StateFlow<PortfolioUiState> = combine(
        // Each source fails on its own: the other one keeps updating the screen.
        feed(
            source = { repository.observeHoldings() },
            last = { lastHoldings },
            save = { lastHoldings = it },
            errorMessage = "Couldn't load your holdings",
        ),
        feed(
            source = { repository.observePrices() },
            last = { lastPrices },
            save = { lastPrices = it },
            errorMessage = "Couldn't update prices",
        ),
    ) { holdings, prices ->
        PortfolioUiState(
            rows = holdings.value.orEmpty().map { (ticker, shares) ->
                PortfolioUiState.Row(ticker, shares, prices.value[ticker]?.let { it * shares })
            },
            loading = holdings.value == null && holdings.error == null,
            error = holdings.error ?: prices.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PortfolioUiState())

    private class Feed<T>(val value: T, val error: String? = null)

    /** Emits the last known value at once, so that neither source waits for the other. */
    private fun <T> feed(
        source: () -> Flow<T>,
        last: () -> T,
        save: (T) -> Unit,
        errorMessage: String,
    ): Flow<Feed<T>> = flow {
        emit(Feed(last()))
        source().collect {
            save(it)
            emit(Feed(it))
        }
    }.catch { emit(Feed(last(), errorMessage)) }

    private companion object {
        /** Long enough to keep the socket open across a configuration change. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
