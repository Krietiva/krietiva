package com.krietiva.feature.contests.di

import com.krietiva.feature.contests.data.remote.ContestsApi
import com.krietiva.feature.contests.data.repository.ContestsRepositoryImpl
import com.krietiva.feature.contests.domain.repository.ContestsRepository
import com.krietiva.feature.contests.presentation.viewmodel.ContestDetailViewModel
import com.krietiva.feature.contests.presentation.viewmodel.ContestFeedViewModel
import com.krietiva.feature.contests.presentation.viewmodel.SubmitContestViewModel
import org.koin.dsl.module

val contestsModule = module {
    single { ContestsApi(get()) }
    single<ContestsRepository> { ContestsRepositoryImpl(get()) }

    factory { ContestFeedViewModel(get(), get()) }
    factory { (contestId: String?) -> com.krietiva.feature.contests.presentation.viewmodel.ContestSubmissionFeedViewModel(get(), contestId) }
    factory { (contestId: String) -> ContestDetailViewModel(contestId, get()) }
    factory { (contestId: String) -> SubmitContestViewModel(contestId, get()) }
    factory { com.krietiva.feature.contests.presentation.viewmodel.CreateContestViewModel(get(), get(), get(), get(), get()) }
    factory { com.krietiva.feature.contests.presentation.viewmodel.JudgeInvitationsViewModel(get()) }
}
