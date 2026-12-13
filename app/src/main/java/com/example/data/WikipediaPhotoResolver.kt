package com.example.data

import com.example.model.PlaceDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

data class WikiMediaPhoto(
    val imageUrl: String,
    val articleTitle: String,
    val articleUrl: String
)

object WikipediaPhotoResolver {

    private val cache = ConcurrentHashMap<String, WikiMediaPhoto>()
    private val failedKeys = ConcurrentHashMap.newKeySet<String>()

    fun getCached(placeId: String): WikiMediaPhoto? = cache[placeId]

    suspend fun resolvePlacePhoto(place: PlaceDetail): WikiMediaPhoto? {
        cache[place.id]?.let { return it }
        if (place.id in failedKeys) return null

        val primaryName = place.name
            .substringBefore("(")
            .substringBefore("&")
            .trim()
        val queries = listOf(
            "$primaryName ${place.city}",
            primaryName,
            "${place.city} ${place.stateName}"
        ).distinct()

        val found = withContext(Dispatchers.IO) {
            var result: WikiMediaPhoto? = null
            for (q in queries) {
                result = fetchFromWikipediaSearch(q)
                if (result != null) break
            }
            result
        }

        if (found != null) {
            cache[place.id] = found
        } else {
            failedKeys.add(place.id)
        }
        return found
    }

    suspend fun resolveByTitle(cacheKey: String, query: String): WikiMediaPhoto? {
        cache[cacheKey]?.let { return it }
        if (cacheKey in failedKeys) return null
        val found = withContext(Dispatchers.IO) { fetchFromWikipediaSearch(query) }
        if (found != null) cache[cacheKey] = found else failedKeys.add(cacheKey)
        return found
    }

    private fun fetchFromWikipediaSearch(query: String): WikiMediaPhoto? {
        return runCatching {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val apiUrl =
                "https://en.wikipedia.org/w/api.php?action=query&generator=search" +
                    "&gsrsearch=$encoded&gsrlimit=3&prop=pageimages|info" +
                    "&piprop=thumbnail|original&pithumbsize=900&inprop=url&format=json"
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "TripzyIndiaTravelApp/1.0 (https://tripzy-india.app)")
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (conn.responseCode != 200) return null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                val pagesObj = root.optJSONObject("query")?.optJSONObject("pages") ?: return null

                // Prefer highest search rank (index) that has a raster image (skip .svg/.ogg/.pdf)
                val candidates = mutableListOf<Pair<Int, WikiMediaPhoto>>()
                val keys = pagesObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val page = pagesObj.optJSONObject(key) ?: continue
                    val idx = page.optInt("index", 99)
                    val title = page.optString("title", "")
                    val fullUrl = page.optString(
                        "fullurl",
                        "https://en.wikipedia.org/wiki/${URLEncoder.encode(title.replace(' ', '_'), "UTF-8")}"
                    )
                    val thumbUrl = page.optJSONObject("thumbnail")?.optString("source").orEmpty()
                    val origUrl = page.optJSONObject("original")?.optString("source").orEmpty()

                    val bestUrl = listOf(thumbUrl, origUrl).firstOrNull { u ->
                        u.startsWith("https://") &&
                            !u.endsWith(".svg", ignoreCase = true) &&
                            !u.endsWith(".pdf", ignoreCase = true) &&
                            !u.endsWith(".tif", ignoreCase = true)
                    }.orEmpty()

                    if (bestUrl.isNotBlank() && title.isNotBlank()) {
                        candidates += idx to WikiMediaPhoto(
                            imageUrl = bestUrl,
                            articleTitle = title,
                            articleUrl = fullUrl
                        )
                    }
                }
                candidates.minByOrNull { it.first }?.second
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
