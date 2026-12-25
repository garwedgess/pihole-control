package eu.wedgess.piholecontrol.data.utils

import io.ktor.http.encodeURLParameter

/**
 * Makes a value one segment of a request path, for example a filter rule. Pi-hole reads "+" in a path as a space, so
 * the usual encoding for paths is not enough: it keeps "+" and "/".
 */
internal fun String.toPathSegment(): String = encodeURLParameter()

/** False for ".", ".." and nothing: OkHttp drops them from a path, and the request would be about something else. */
internal fun String.fitsInPathSegment(): Boolean = isNotEmpty() && this != "." && this != ".."
