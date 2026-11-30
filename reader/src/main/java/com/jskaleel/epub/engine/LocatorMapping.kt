package com.jskaleel.epub.engine

import com.jskaleel.epub.model.BookLocation
import org.json.JSONException
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator

internal fun Locator.toBookLocation(): BookLocation = BookLocation(toJSON().toString())

/** Returns null for JSON that is not a valid locator, e.g. from a future version. */
internal fun BookLocation.toLocator(): Locator? = try {
    Locator.fromJSON(JSONObject(json))
} catch (_: JSONException) {
    null
}
