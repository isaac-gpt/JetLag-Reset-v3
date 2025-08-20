package com.example.jetlagresetv3

import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext

/**
 * Simple offline airport autocomplete.
 * Typing "YVR" or "Vancouver" returns matching airports from AirportRepository.
 *
 * onSelected is called when the user taps a suggestion.
 */
@Composable
fun AirportAutocomplete(
    label: String,
    initialText: String = "",
    onSelected: (Airport) -> Unit
) {
    val ctx = LocalContext.current
    var query by remember { mutableStateOf(initialText) }
    var results by remember { mutableStateOf(listOf<Airport>()) }
    var showResults by remember { mutableStateOf(false) }

    // Debounced search: observe 'query' changes, wait 200ms, then search on IO dispatcher
    LaunchedEffect(Unit) {
        snapshotFlow { query.trim() }
            .debounce(200L)
            .collectLatest { q ->
                if (q.isBlank()) {
                    results = emptyList()
                    showResults = false
                } else {
                    val safeQuery = normalizeQuery(q)
                    val found = withContext(Dispatchers.IO) {
                        try {
                            AirportRepository.search(ctx, safeQuery, limit = 12)
                        } catch (e: Exception) {
                            Log.e("AirportAutocomplete", "search failed", e)
                            emptyList<Airport>()
                        }
                    }
                    results = found
                    showResults = found.isNotEmpty()
                }
            }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = { new ->
                query = new
            },
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (showResults) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(results) { airport ->
                        AirportSuggestionRow(airport = airport, onClick = {
                            // set the text and notify selection
                            query = "${airport.code} — ${airport.city}"
                            showResults = false
                            onSelected(airport)
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun AirportSuggestionRow(airport: Airport, onClick: () -> Unit) {
    Column(modifier = Modifier
        .fillMaxWidth()
        .clickable { onClick() }
        .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(text = airport.code, style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = "${airport.city}${if (airport.country.isNotBlank()) ", ${airport.country}" else ""}", style = MaterialTheme.typography.bodyLarge)
        }
        if (airport.name.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = airport.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Helper to normalize user input for more robust matching (remove diacritics, trim).
 * This matches the small normalizer used elsewhere.
 */
private fun normalizeQuery(s: String): String {
    val normalized = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
        .replace("\\p{M}".toRegex(), "")
    return normalized.trim()
}