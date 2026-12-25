package eu.wedgess.piholecontrol.data.network

import java.io.File

/**
 * Earlier versions cached answers of Pi-holes on disk. Deleting the folder does not promise that what was in it cannot
 * be recovered from the storage of the phone.
 */
fun removeHttpCacheOfEarlierVersions(cacheDirectory: File) {
    File(cacheDirectory, "ktor").deleteRecursively()
}
