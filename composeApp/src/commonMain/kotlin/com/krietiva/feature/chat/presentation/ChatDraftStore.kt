package com.krietiva.feature.chat.presentation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Keeps unsent chat drafts across navigation so leaving a ChatRoomScreen without sending
 * preserves the draft and displays "Draft: ..." in ChatListScreen.
 */
object ChatDraftStore {
    private val _drafts = MutableStateFlow<Map<String, String>>(emptyMap())
    val drafts: StateFlow<Map<String, String>> = _drafts.asStateFlow()

    fun getDraft(chatId: String): String = _drafts.value[chatId].orEmpty()

    fun saveDraft(chatId: String, text: String) {
        val current = _drafts.value.toMutableMap()
        if (text.isBlank()) {
            current.remove(chatId)
        } else {
            current[chatId] = text
        }
        _drafts.value = current
    }

    fun clearDraft(chatId: String) {
        saveDraft(chatId, "")
    }
}
