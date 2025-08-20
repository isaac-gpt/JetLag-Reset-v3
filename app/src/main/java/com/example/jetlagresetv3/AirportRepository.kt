package com.example.jetlagresetv3

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.InputStreamReader
import java.text.Normalizer
import java.util.Locale
import kotlin.math.min

object AirportRepository {
    private const val TAG = "AirportRepository"

    @Volatile
    private var cache: List<Airport> = emptyList()

    /**
     * Load airports.json from res/raw/airports.json into memory once.
     * Defensive: if resource not found or parse fails, use builtin fallback.
     */
    fun getAll(context: Context): List<Airport> {
        if (cache.isNotEmpty()) return cache
        try {
            val resId = context.resources.getIdentifier("airports", "raw", context.packageName)
            if (resId == 0) {
                Log.w(TAG, "res/raw/airports.json not found (resId==0). Using fallback list.")
                cache = builtinFallback()
                return cache
            }
            val inputStream = context.resources.openRawResource(resId)
            InputStreamReader(inputStream).use { reader ->
                val type = object : TypeToken<List<Airport>>() {}.type
                val list: List<Airport> = Gson().fromJson(reader, type) ?: emptyList()
                if (list.isEmpty()) {
                    Log.w(TAG, "Parsed airports.json was empty - using fallback")
                    cache = builtinFallback()
                } else {
                    cache = list
                    Log.i(TAG, "Loaded airports.json (${cache.size} entries). Example: ${cache.take(min(5, cache.size))}")
                }
                return cache
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load airports.json, using fallback", e)
            cache = builtinFallback()
            return cache
        }
    }

    private fun builtinFallback(): List<Airport> {
        return listOf(
            Airport("YVR", "Vancouver", "Canada", "Vancouver International Airport", "America/Vancouver"),
            Airport("LAX", "Los Angeles", "USA", "Los Angeles International Airport", "America/Los_Angeles"),
            Airport("JFK", "New York", "USA", "John F. Kennedy International Airport", "America/New_York"),
            Airport("LHR", "London", "UK", "Heathrow Airport", "Europe/London"),
            Airport("HND", "Tokyo", "Japan", "Haneda Airport", "Asia/Tokyo")
        )
    }

    /**
     * Robust search:
     *  - normalize (remove diacritics, lowercase)
     *  - split query into tokens (so "new yo" matches "New York")
     *  - ranking: code startsWith, city startsWith, then contains
     *  - returns up to `limit` items
     */
    fun search(context: Context, query: String, limit: Int = 12): List<Airport> {
        val qRaw = query.trim()
        if (qRaw.isEmpty()) return emptyList()

        val qNorm = normalize(qRaw)
        val tokens = qNorm.split(Regex("\\s+")).filter { it.isNotBlank() }

        val list = try {
            getAll(context)
        } catch (e: Exception) {
            Log.w(TAG, "getAll threw, using fallback", e)
            builtinFallback()
        }

        // prepare normalized fields once
        val enriched = list.mapNotNull { a ->
            try {
                val codeNorm = normalize(a.code)
                val cityNorm = normalize(a.city)
                val nameNorm = normalize(a.name)
                Triple(a, codeNorm, cityNorm + " " + nameNorm)
            } catch (e: Exception) {
                Log.w(TAG, "Skipping malformed airport entry: $a", e)
                null
            }
        }

        val startsCode = mutableListOf<Airport>()
        val startsCity = mutableListOf<Airport>()
        val contains = mutableListOf<Airport>()

        loop@ for ((a, codeNorm, cityAndName) in enriched) {
            // match all tokens (so "new yo" requires both 'new' and 'yo' somewhere)
            val matchesAllTokens = tokens.all { t -> codeNorm.contains(t) || cityAndName.contains(t) }
            if (!matchesAllTokens) continue@loop

            // rank
            when {
                codeNorm.startsWith(tokens.first()) -> startsCode += a
                cityAndName.startsWith(tokens.joinToString(" ")) -> startsCity += a
                cityAndName.startsWith(tokens.first()) -> startsCity += a
                codeNorm.contains(tokens.first()) || cityAndName.contains(tokens.first()) -> contains += a
                else -> {
                    // fallback: include if any token found
                    if (tokens.any { t -> codeNorm.contains(t) || cityAndName.contains(t) }) {
                        contains += a
                    }
                }
            }
        }

        val results = (startsCode + startsCity + contains).distinct().take(limit)
        Log.d(TAG, "search('$qRaw') -> ${results.size} results (tokens=${tokens.joinToString(",")})")
        return results
    }

    private fun normalize(s: String): String {
        if (s.isBlank()) return ""
        val noDiacritics = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}"), "")
        // collapse multiple spaces
        return noDiacritics.replace(Regex("\\s+"), " ").trim()
    }
}