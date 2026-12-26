package eu.wedgess.piholecontrol.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import eu.wedgess.piholecontrol.data.api.AdlistApiService
import eu.wedgess.piholecontrol.data.api.AdlistApiServiceImpl
import eu.wedgess.piholecontrol.data.api.AuthApiService
import eu.wedgess.piholecontrol.data.api.AuthApiServiceImpl
import eu.wedgess.piholecontrol.data.api.DashboardApiService
import eu.wedgess.piholecontrol.data.api.DashboardApiServiceImpl
import eu.wedgess.piholecontrol.data.api.DiagnosisApiService
import eu.wedgess.piholecontrol.data.api.DiagnosisApiServiceImpl
import eu.wedgess.piholecontrol.data.api.FilterRulesApiService
import eu.wedgess.piholecontrol.data.api.FilterRulesApiServiceImpl
import eu.wedgess.piholecontrol.data.api.GroupApiService
import eu.wedgess.piholecontrol.data.api.GroupApiServiceImpl
import eu.wedgess.piholecontrol.data.api.LocalDnsApiService
import eu.wedgess.piholecontrol.data.api.LocalDnsApiServiceImpl
import eu.wedgess.piholecontrol.data.api.LogsApiService
import eu.wedgess.piholecontrol.data.api.LogsApiServiceImpl
import eu.wedgess.piholecontrol.data.api.StatisticsApiService
import eu.wedgess.piholecontrol.data.api.StatisticsApiServiceImpl
import eu.wedgess.piholecontrol.data.api.StatusApiService
import eu.wedgess.piholecontrol.data.api.StatusApiServiceImpl
import eu.wedgess.piholecontrol.data.network.PiHoleRequestExecutor
import eu.wedgess.piholecontrol.data.network.tls.HttpClientProvider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ServicesModule {

    @Provides
    @Singleton
    fun provideStatusApiService(
        requestExecutor: PiHoleRequestExecutor
    ): StatusApiService = StatusApiServiceImpl(requestExecutor)

    @Provides
    @Singleton
    fun provideDashboardApi(
        requestExecutor: PiHoleRequestExecutor
    ): DashboardApiService = DashboardApiServiceImpl(requestExecutor)

    @Provides
    @Singleton
    fun provideDiagnosisApi(
        requestExecutor: PiHoleRequestExecutor
    ): DiagnosisApiService = DiagnosisApiServiceImpl(requestExecutor)

    @Provides
    @Singleton
    fun provideFiltersApi(
        requestExecutor: PiHoleRequestExecutor
    ): FilterRulesApiService = FilterRulesApiServiceImpl(requestExecutor)

    @Provides
    @Singleton
    fun provideLocalDnsApi(
        requestExecutor: PiHoleRequestExecutor
    ): LocalDnsApiService = LocalDnsApiServiceImpl(requestExecutor)

    @Provides
    @Singleton
    fun provideLogsApi(
        requestExecutor: PiHoleRequestExecutor
    ): LogsApiService = LogsApiServiceImpl(requestExecutor)

    @Provides
    @Singleton
    fun provideStatisticsApi(
        requestExecutor: PiHoleRequestExecutor
    ): StatisticsApiService = StatisticsApiServiceImpl(requestExecutor)

    @Provides
    @Singleton
    fun provideAuthApi(httpClients: HttpClientProvider): AuthApiService = AuthApiServiceImpl(httpClients)

    @Provides
    @Singleton
    fun provideAdlistApi(
        requestExecutor: PiHoleRequestExecutor
    ): AdlistApiService = AdlistApiServiceImpl(requestExecutor)

    @Provides
    @Singleton
    fun provideGroupApi(
        requestExecutor: PiHoleRequestExecutor
    ): GroupApiService = GroupApiServiceImpl(requestExecutor)
}
