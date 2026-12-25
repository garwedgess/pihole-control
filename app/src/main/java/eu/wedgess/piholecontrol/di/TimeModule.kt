package eu.wedgess.piholecontrol.di

import android.os.SystemClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlin.random.Random
import kotlin.time.AbstractLongTimeSource
import kotlin.time.DurationUnit
import kotlin.time.TimeSource

@Module
@InstallIn(SingletonComponent::class)
object TimeModule {

    @Provides
    fun provideTimeSource(): TimeSource.WithComparableMarks = TimeSinceBoot

    @Provides
    fun provideRandom(): Random = Random.Default
}

/** Nobody can set this clock, and it runs while the phone sleeps. The default one stands still then. */
private object TimeSinceBoot : AbstractLongTimeSource(DurationUnit.NANOSECONDS) {
    override fun read(): Long = SystemClock.elapsedRealtimeNanos()
}
