package com.example.jetlagresetv3

/**
 * Airport data model.
 *
 * This includes optional fields (country, name, timezone) with default values so existing
 * calls that only pass code & city continue to work without changes.
 */
data class Airport(
    val code: String,             // IATA code, e.g. "YVR"
    val city: String,             // City name, e.g. "Vancouver"
    val country: String = "",     // Country name, e.g. "Canada" (optional)
    val name: String = "",        // Full airport name (optional)
    val timezone: String = ""     // IANA timezone, e.g. "America/Vancouver" (optional)
)