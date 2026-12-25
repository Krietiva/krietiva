package com.krietiva.feature.chat.di

import com.krietiva.com.core.network.ApiConstants
import com.krietiva.feature.chat.data.local.ChatLocalDataSource
import com.krietiva.feature.chat.data.media.ChatMediaUploadService
import com.krietiva.feature.chat.data.media.ImageCompressor
import com.krietiva.feature.chat.data.remote.ChatApi
import com.krietiva.feature.chat.data.repository.ChatRepositoryImpl
import com.krietiva.feature.chat.domain.repository.ChatRepository
import com.krietiva.feature.chat.domain.ChatEventBus
import com.krietiva.feature.chat.presentation.info.GroupInfoViewModel
import com.krietiva.feature.chat.presentation.list.ChatListViewModel
import com.krietiva.feature.chat.presentation.room.ChatRoomViewModel
import com.krietiva.feature.chat.presentation.settings.GroupSettingsViewModel
import com.krietiva.feature.chat.presentation.screen.UserSearchViewModel
import com.krietiva.feature.chat.presentation.screen.CreateGroupViewModel
import org.koin.dsl.module

val chatModule = module {
    single { ChatApi(get()) }
    single { ChatLocalDataSource(get()) }
    single<ChatRepository> { ChatRepositoryImpl(get(), get(), get()) }
    single { ChatEventBus() }
    single { ImageCompressor() }
    single { 
        ChatMediaUploadService(
            httpClient = get(),
            baseUrl = ApiConstants.BASE_URL,
            authToken = "", // Token will be fetched dynamically
            imageCompressor = get()
        )
    }
    
    factory { ChatListViewModel(get(), get(), get(), get()) }
    factory { (chatId: String) -> ChatRoomViewModel(chatId, get(), get(), get(), get(), get()) }
    factory { (chatId: String) -> GroupSettingsViewModel(chatId, get(), get(), get()) }
    factory { (chatId: String) -> GroupInfoViewModel(chatId, get()) }
    factory { UserSearchViewModel(get()) }
    factory { CreateGroupViewModel(get(), get()) }
}
