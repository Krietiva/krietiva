package com.krietiva.com.core.location

import com.krietiva.com.core.network.NetworkResult
import com.krietiva.feature.wallet.domain.model.ExchangeRate
import com.krietiva.feature.wallet.domain.repository.WalletRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Centralized currency provider that:
 * 1. Detects user's country via LocationProvider (SIM/carrier-based)
 * 2. Maps country to fiat currency via CurrencyMapper
 * 3. Fetches and caches exchange rate from the API
 * 4. Auto-refreshes every 5 minutes
 *
 * All screens (wallet, shop, tip, etc.) should use this single source of truth.
 */
class UserCurrencyProvider(
    private val locationProvider: LocationProvider,
    private val walletRepository: WalletRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val countryCode: String by lazy { locationProvider.getCurrentCountry() }
    val currencyCode: String by lazy { locationProvider.getCurrentCurrency() }

    private val _exchangeRate = MutableStateFlow<ExchangeRate?>(null)
    val exchangeRate: StateFlow<ExchangeRate?> = _exchangeRate.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var isStarted = false

    fun start() {
        if (!isStarted) {
            isStarted = true
            startAutoRefresh()
        }
    }

    fun fetchExchangeRate() {
        scope.launch {
            _isLoading.value = true
            when (val result = walletRepository.getExchangeRate(currencyCode)) {
                is NetworkResult.Success -> {
                    _exchangeRate.value = result.data
                }
                is NetworkResult.Error -> {
                    // Keep previous rate if available
                    println("Exchange rate fetch failed: ${result.message}")
                }
                is NetworkResult.Loading -> {}
            }
            _isLoading.value = false
        }
    }

    /**
     * Convert Kr amount to user's local fiat currency.
     * Returns 0.0 if exchange rate is not yet loaded.
     * 
     * New tokenomics: 1 Kr = 1 KES, 1 USD = 135 KES
     * Therefore: 1 Kr = 1/135 USD = 0.00740740741 USD
     * 
     * Formula: Fiat = (Kr / 135) × UsdToLocalRate
     * Example KES: (5 Kr / 135) × 135 = 5 KES ✓
     * Example TZS: (5 Kr / 135) × 2300 = 85.2 TZS ✓
     * Example UGX: (5 Kr / 135) × 3700 = 137 UGX ✓
     */
    /**
     * Canonical conversion: 1 Kr = 1 KES, anchored to live USD/KES cross rate.
     * Prefers backend sellRate (already 1 Kr -> localCurrency) whenever available.
     */
    fun krToFiat(krAmount: Double): Double {
        if (krAmount <= 0.0) return 0.0
        val rate = _exchangeRate.value
        val krToFiatRate = when {
            rate != null && rate.sellRate > 0.0 -> rate.sellRate
            rate != null && rate.baseRate > 0.0 -> rate.baseRate / 135.0
            else -> fallbackRateFor(currencyCode) / 135.0
        }
        return krAmount * krToFiatRate
    }

    /**
     * Canonical conversion: local fiat -> Kr (anchored to 1 Kr = 1 KES).
     * Prefers backend sellRate (already 1 Kr -> localCurrency) whenever available.
     */
    fun convertLocalToKr(localAmount: Double): Double {
        if (localAmount <= 0.0) return 0.0
        val rate = _exchangeRate.value
        val krToFiatRate = when {
            rate != null && rate.sellRate > 0.0 -> rate.sellRate
            rate != null && rate.baseRate > 0.0 -> rate.baseRate / 135.0
            else -> fallbackRateFor(currencyCode) / 135.0
        }
        return if (krToFiatRate > 0.0) localAmount / krToFiatRate else 0.0
    }

    private fun fallbackRateFor(currency: String): Double = when (currency.uppercase()) {
        "KES", "KR" -> 135.0
        "USD" -> 1.0
        "EUR" -> 0.92
        "GBP" -> 0.79
        "TZS" -> 2300.0
        "UGX" -> 3700.0
        "RWF" -> 1300.0
        "NGN" -> 1500.0
        "ZAR" -> 18.5
        "GHS" -> 15.0
        else -> 135.0
    }

    /**
     * Get the local currency symbol (e.g., "KES", "UGX")
     */
    val localCurrencySymbol: String
        get() = currencyCode

    /**
     * Format amount in local currency
     */
    fun formatLocalCurrency(amount: Double): String {
        return "$currencyCode ${String.format("%.2f", amount)}"
    }

    /**
     * Format Kr amount with Kr symbol: "Kr 500"
     */
    fun formatWithKr(krAmount: Double): String {
        return com.krietiva.com.core.util.KrCurrencyFormatter.formatKr(krAmount)
    }

    /**
     * Format Kr with fiat equivalent: "Kr.500 (~KES 850)"
     */
    fun formatWithFiat(krAmount: Double): String {
        val fiat = krToFiat(krAmount)
        return com.krietiva.com.core.util.KrCurrencyFormatter.formatKrWithFiat(
            krAmount, fiat, currencyCode
        )
    }

    private fun startAutoRefresh() {
        scope.launch {
            while (true) {
                fetchExchangeRate()
                delay(REFRESH_INTERVAL_MS)
            }
        }
    }

    companion object {
        private const val REFRESH_INTERVAL_MS = 5 * 60 * 1000L // 5 minutes
    }
}
