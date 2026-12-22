package portfolio

import kotlinx.coroutines.flow.Flow

data class Holding(val ticker: String, val shares: Int)

interface PortfolioRepository {
    /** The user's holdings; emits again whenever one is bought or sold. */
    fun observeHoldings(): Flow<List<Holding>>

    /** Price per share by ticker, pushed over a socket. */
    fun observePrices(): Flow<Map<String, Double>>
}
