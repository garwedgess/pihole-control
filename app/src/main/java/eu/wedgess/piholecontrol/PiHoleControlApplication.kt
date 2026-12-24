package eu.wedgess.piholecontrol

import android.app.Application
import android.content.pm.ApplicationInfo
import android.util.Log
import com.jakewharton.threetenabp.AndroidThreeTen
import dagger.hilt.android.HiltAndroidApp
import eu.wedgess.piholecontrol.data.network.removeHttpCacheOfEarlierVersions
import eu.wedgess.piholecontrol.utils.PrivateLogTree
import timber.log.Timber
import kotlin.concurrent.thread

@HiltAndroidApp
class PiHoleControlApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        AndroidThreeTen.init(this)
        val isDebuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        Timber.plant(PrivateLogTree(minimumPriority = if (isDebuggable) Log.VERBOSE else Log.WARN))
        thread { removeHttpCacheOfEarlierVersions(cacheDir) }
    }
}
