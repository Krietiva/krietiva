package com.krietiva.feature.wallet.presentation.viewmodel

import cafe.adriel.voyager.core.model.ScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import com.krietiva.com.core.location.LocationProvider
import com.krietiva.com.core.location.CurrencyMapper
import com.krietiva.com.core.network.NetworkResult
import com.krietiva.feature.wallet.domain.model.Transaction
import com.krietiva.feature.wallet.domain.model.WalletBalance
import com.krietiva.feature.wallet.domain.repository.WalletRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.krietiva.com.core.network.WebSocketService
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

sealed class WalletState {
    data object Loading : WalletState()
    data class Success(val balance: WalletBalance, val recentTransactions: List<Transaction>) : WalletState()
    data class Error(val message: String) : WalletState()
}

class WalletViewModel(
    private val walletRepository: WalletRepository,
    private val webSocketService: WebSocketService
) : ScreenModel {

    private val _state = MutableStateFlow<WalletState>(WalletState.Loading)
    val state: StateFlow<WalletState> = _state.asStateFlow()

    private var isInitialized = false

    private fun ensureInitialized() {
        if (!isInitialized) {
            isInitialized = true
            webSocketService.connect()
            listenForWalletUpdates()
        }
    }

    private fun listenForWalletUpdates() {
        screenModelScope.launch {
            webSocketService.walletFlow.collectLatest { payload ->
                try {
                    val jsonObj = Json.parseToJsonElement(payload).jsonObject
                    val newBalanceStr = jsonObj["krBalance"]?.jsonPrimitive?.content ?: return@collectLatest
                    
                    val currentState = _state.value
                    if (currentState is WalletState.Success) {
                        try {
                            val newBalance = newBalanceStr.toDouble()
                            val updatedBalance = currentState.balance.copy(krBalance = newBalance)
                            _state.value = currentState.copy(balance = updatedBalance)
                        } catch (e: NumberFormatException) {
                            // Safely ignore parse failures
                        }
                    }
                } catch (e: Exception) {
                    println("WebSocket Wallet parsing failed: ${e.message}")
                }
            }
        }
    }

    fun fetchWalletData(countryCode: String) {
        ensureInitialized()
        val targetCurrency = CurrencyMapper.getCurrencyForCountry(countryCode)
        screenModelScope.launch {
            _state.value = WalletState.Loading
            
            try {
                val balanceResult = walletRepository.getBalance(targetCurrency)
                if (balanceResult is NetworkResult.Error) {
                    println("❌ Balance fetch error: ${balanceResult.message}")
                    _state.value = WalletState.Error(balanceResult.message)
                    return@launch
                }
                
                val txResult = walletRepository.getTransactions(limit = 10, offset = 0)
                if (txResult is NetworkResult.Error) {
                    println("❌ Transactions fetch error: ${txResult.message}")
                    _state.value = WalletState.Error(txResult.message)
                    return@launch
                }

                val balance = (balanceResult as NetworkResult.Success).data
                val txList = (txResult as NetworkResult.Success).data
                
                _state.value = WalletState.Success(balance, txList)
            } catch (e: Exception) {
                println("❌ Wallet fetch exception: ${e.message}")
                e.printStackTrace()
                _state.value = WalletState.Error(e.message ?: "Unknown error")
            }
        }
    }

    override fun onDispose() {
        webSocketService.disconnect()
        super.onDispose()
    }
}
