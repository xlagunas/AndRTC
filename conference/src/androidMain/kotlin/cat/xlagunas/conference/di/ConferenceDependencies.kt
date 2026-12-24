package cat.xlagunas.conference.di

import android.app.Application
import cat.xlagunas.call.CallRepository
import cat.xlagunas.call.IceServerRepository
import cat.xlagunas.conference.ConferenceSettings
import cat.xlagunas.core.scheduler.CoroutineDispatchers
import okhttp3.OkHttpClient

/** What the conference needs from the app. The application graph implements it. */
interface ConferenceDependencies {
    fun application(): Application

    fun okHttpClient(): OkHttpClient

    fun callRepository(): CallRepository

    fun iceServerRepository(): IceServerRepository

    fun coroutineDispatchers(): CoroutineDispatchers

    fun conferenceSettings(): ConferenceSettings
}

/** Implemented by the `Application`, so [cat.xlagunas.conference.ui.ConferenceActivity] can reach its dependencies. */
interface HasConferenceDependencies {
    fun conferenceDependencies(): ConferenceDependencies
}
