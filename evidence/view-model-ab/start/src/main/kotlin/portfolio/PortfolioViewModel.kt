package portfolio

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow

/** State of the portfolio screen; the Compose screen collects [uiState]. */
class PortfolioViewModel(private val repository: PortfolioRepository) : ViewModel() {
    val uiState: StateFlow<PortfolioUiState>
        get() = TODO()
}
