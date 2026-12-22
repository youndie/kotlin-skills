package portfolio

data class PortfolioUiState(
    val rows: List<Row> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
) {
    /** [value] is null while the price of [ticker] is unknown. */
    data class Row(val ticker: String, val shares: Int, val value: Double?)
}
