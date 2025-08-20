package com.example.jetlagresetv3.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.ExperimentalComposeUiApi
import org.threeten.bp.LocalDate
import org.threeten.bp.LocalTime
import org.threeten.bp.format.DateTimeFormatter
import java.util.Calendar

// Local lightweight airport model
data class LocalAirport(val code: String, val city: String, val timezone: String? = null) {
    val display get() = "$code — $city"
}

private val defaultAirports = listOf(
    LocalAirport("YVR", "Vancouver", "America/Vancouver"),
    LocalAirport("YYZ", "Toronto", "America/Toronto"),
    LocalAirport("LAX", "Los Angeles", "America/Los_Angeles"),
    LocalAirport("JFK", "New York", "America/New_York")
)

@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AutocompleteTextField(
    backingState: MutableState<String?>,
    label: String,
    airportSearch: (String) -> List<LocalAirport>,
    minQueryLengthToShow: Int = 1,
    modifier: Modifier = Modifier,
    onItemSelected: (LocalAirport) -> Unit = {}
) {
    val query = backingState.value ?: ""
    var expanded by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }

    val filtered by remember(query) {
        derivedStateOf {
            val q = query.trim()
            if (q.length < minQueryLengthToShow) emptyList()
            else {
                try {
                    airportSearch(q).distinctBy { it.display }.take(8)
                } catch (t: Throwable) {
                    emptyList()
                }
            }
        }
    }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                backingState.value = if (it.isBlank()) null else it
                expanded = true
            },
            label = { Text(label) },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
        )

        DropdownMenu(
            expanded = expanded && filtered.isNotEmpty(),
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth()
        ) {
            filtered.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.display) },
                    onClick = {
                        backingState.value = item.display
                        onItemSelected(item)
                        expanded = false
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NewTripFullQuestionnaire(
    onDismiss: () -> Unit,
    onCreateTrip: (com.example.jetlagresetv3.ui.Trip) -> Unit,
    use24Hour: Boolean = true,
    airportSearch: (String) -> List<LocalAirport> = { query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else defaultAirports.filter { it.city.lowercase().contains(q) || it.code.lowercase().contains(q) }
    }
) {
    val ctx = LocalContext.current
    var step by remember { mutableStateOf(0) } // Tracking steps

    // Define trip details
    data class FlightLegInput(
        val originText: MutableState<String?>,
        val destText: MutableState<String?>,
        val departDate: MutableState<LocalDate>,
        val departTime: MutableState<LocalTime>,
        val arriveDate: MutableState<LocalDate>,
        val arriveTime: MutableState<LocalTime>,
        val seat: MutableState<String>
    )

    val legs = remember { mutableStateListOf<FlightLegInput>() }

    // Default first leg (origin -> destination)
    if (legs.isEmpty()) {
        legs += FlightLegInput(
            originText = mutableStateOf(null),
            destText = mutableStateOf(null),
            departDate = mutableStateOf(LocalDate.now()),
            departTime = mutableStateOf(LocalTime.of(9, 0)),
            arriveDate = mutableStateOf(LocalDate.now()),
            arriveTime = mutableStateOf(LocalTime.of(17, 0)),
            seat = mutableStateOf("Not assigned")
        )
    }

    // UI helpers: Date & Time pickers
    fun showDatePicker(context: Context, initial: LocalDate, onDateSelected: (LocalDate) -> Unit) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, initial.year)
            set(Calendar.MONTH, initial.monthValue - 1)
            set(Calendar.DAY_OF_MONTH, initial.dayOfMonth)
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                onDateSelected(LocalDate.of(year, month + 1, day))
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    fun showTimePicker(context: Context, initial: LocalTime, onTimeSelected: (LocalTime) -> Unit) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, initial.hour)
            set(Calendar.MINUTE, initial.minute)
        }
        TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                onTimeSelected(LocalTime.of(hourOfDay, minute))
            },
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            use24Hour
        ).show()
    }

    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text("Create Trip", fontSize = 18.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 320.dp, max = 720.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                when (step) {
                    0 -> {
                        Text("Quick start or full questionnaire", fontSize = 16.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Answer the flight questions to get an immediate plan, or continue to the rest of the questions to unlock advanced personalization.")
                        Spacer(Modifier.height(12.dp))
                        Row {
                            Button(onClick = { step = 1 }) {
                                Text("Create quick plan (flight only)")
                            }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(onClick = { step = 1 }) {
                                Text("Answer more questions")
                            }
                        }
                    }

                    1 -> {
                        // Departure Flight
                        val leg = legs[0]
                        Text("Departure airport or city", fontSize = 16.sp)
                        Spacer(Modifier.height(8.dp))
                        AutocompleteTextField(
                            backingState = leg.originText,
                            label = "Origin (city or airport, e.g., Vancouver or YVR)",
                            airportSearch = airportSearch,
                            onItemSelected = { item -> leg.originText.value = item.display }
                        )

                        Spacer(Modifier.height(8.dp))
                        Row {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Departure date")
                                OutlinedButton(onClick = { showDatePicker(ctx, leg.departDate.value) { d -> leg.departDate.value = d } }) {
                                    Text(leg.departDate.value.format(DateTimeFormatter.ofPattern("MMM d, yyyy")))
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Departure time")
                                OutlinedButton(onClick = { showTimePicker(ctx, leg.departTime.value) { t -> leg.departTime.value = t } }) {
                                    Text(leg.departTime.value.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a")))
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Text("Assigned seat")
                        DropdownSelectorString(
                            options = listOf("Window", "Aisle", "Middle", "Not assigned"),
                            selectedIndex = when (leg.seat.value) {
                                "Window" -> 0
                                "Aisle" -> 1
                                "Middle" -> 2
                                else -> 3
                            },
                            onSelected = { idx ->
                                leg.seat.value = when (idx) {
                                    0 -> "Window"
                                    1 -> "Aisle"
                                    2 -> "Middle"
                                    else -> "Not assigned"
                                }
                            }
                        )
                    }

                    2 -> {
                        // Arrival Flight
                        val leg = legs[0]
                        Text("Arrival airport or city", fontSize = 16.sp)
                        Spacer(Modifier.height(8.dp))
                        AutocompleteTextField(
                            backingState = leg.destText,
                            label = "Destination (city or airport, e.g., Tokyo or NRT)",
                            airportSearch = airportSearch,
                            onItemSelected = { item -> leg.destText.value = item.display }
                        )

                        Spacer(Modifier.height(8.dp))
                        Row {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Arrival date")
                                OutlinedButton(onClick = { showDatePicker(ctx, leg.arriveDate.value) { d -> leg.arriveDate.value = d } }) {
                                    Text(leg.arriveDate.value.format(DateTimeFormatter.ofPattern("MMM d, yyyy")))
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Arrival time")
                                OutlinedButton(onClick = { showTimePicker(ctx, leg.arriveTime.value) { t -> leg.arriveTime.value = t } }) {
                                    Text(leg.arriveTime.value.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a")))
                                }
                            }
                        }
                    }

                    3 -> {
                        // Mission-Critical Event
                        Text("Do you have a mission-critical event?", fontSize = 16.sp)
                        Spacer(Modifier.height(8.dp))
                        Row {
                            Button(onClick = { /* Implement action for Yes */ }) {
                                Text("Yes")
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { /* Implement action for No */ }) {
                                Text("No")
                            }
                        }
                    }

                    4 -> {
                        // Trip Purpose
                        Text("Primary trip purpose", fontSize = 16.sp)
                        Spacer(Modifier.height(8.dp))
                        // Add multi-select dropdown for purpose
                    }

                    5 -> {
                        // Chronotype & Sleep Pattern
                        Text("Chronotype & Sleep Pattern", fontSize = 16.sp)
                        Spacer(Modifier.height(8.dp))
                        // Add 8 questions related to sleep
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false)
    )
}
