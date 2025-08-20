package com.example.jetlagresetv3.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import org.threeten.bp.*
import org.threeten.bp.format.DateTimeFormatter
import org.threeten.bp.temporal.ChronoUnit
import java.text.Normalizer
import java.util.Calendar
import kotlin.math.max

// offline Airport model & repository
import com.example.jetlagresetv3.Airport
import com.example.jetlagresetv3.AirportRepository

// reuse ProfileScreen if present
import com.example.jetlagresetv3.ui.ProfileScreen

// ------------------- Models -------------------
data class FlightSegment(
    val originCity: String,
    val originZone: ZoneId,
    val departLocal: LocalDateTime,
    val destCity: String,
    val destZone: ZoneId,
    val arriveLocal: LocalDateTime,
    val seat: SeatType
)

enum class SeatType { WINDOW, AISLE, MIDDLE, NOT_ASSIGNED }

data class Trip(
    val id: String,
    val name: String,
    val outbound: FlightSegment,
    val ret: FlightSegment?,
    val legs: List<FlightSegment> = emptyList(),
    val planIntensity: PlanIntensity = PlanIntensity.MODERATE,
    var melatoninAllowed: Boolean = false,
    val color: Color = Color(0xFF1565C0),
    var completedAndSaved: Boolean = false
)

enum class PlanIntensity { RELAXED, MODERATE, STRICT }

// deterministic color palette
private val PREASSIGNED_COLORS = listOf(
    Color(0xFF1565C0),
    Color(0xFF7C3AED),
    Color(0xFF10B981),
    Color(0xFFF59E0B),
    Color(0xFFEF4444),
    Color(0xFF8B5CF6)
)

// ------------------- FlightDeck UI -------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlightDeck(
    onBackClick: () -> Unit = {},
    isDarkMode: Boolean = false,
    onToggleDarkMode: () -> Unit = {},
    redShiftEnabled: Boolean = false,
    onToggleRedShift: () -> Unit = {},
    use24Hour: Boolean = false,
    onToggle24Hour: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // context for repository calls
    val ctx = LocalContext.current

    // ticking clock
    var tickMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            tickMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // app state
    val activeTrips = remember { mutableStateListOf<Trip>() }
    val flightLog = remember { mutableStateListOf<Trip>() }
    var activeFlightTabIndex by remember { mutableStateOf(0) }
    var showNewTripDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    // curated mapping city -> ZoneId (fallback)
    val cityOptions = listOf(
        "Vancouver" to ZoneId.of("America/Vancouver"),
        "Tokyo" to ZoneId.of("Asia/Tokyo"),
        "Amsterdam" to ZoneId.of("Europe/Amsterdam"),
        "São Paulo" to ZoneId.of("America/Sao_Paulo"),
        "New York" to ZoneId.of("America/New_York"),
        "London" to ZoneId.of("Europe/London"),
        "Los Angeles" to ZoneId.of("America/Los_Angeles")
    )

    // theming
    val backgroundBrush = remember(redShiftEnabled, isDarkMode) {
        if (redShiftEnabled) {
            Brush.verticalGradient(
                colors = listOf(
                    if (isDarkMode) Color(0xFF2B0F0E) else Color(0xFFFFF4EE),
                    if (isDarkMode) Color(0xFF3A120F) else Color(0xFFFFEDE5)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    if (isDarkMode) Color(0xFF0C0F13) else Color(0xFFE6F0FA),
                    if (isDarkMode) Color(0xFF111215) else Color(0xFFFFFFFF)
                )
            )
        }
    }

    val surfaceBg: Color = when {
        redShiftEnabled && isDarkMode -> Color(0xFF3A120F)
        redShiftEnabled && !isDarkMode -> Color(0xFFFFF6F0)
        isDarkMode -> Color(0xFF0F1418)
        else -> Color.White
    }

    val tabInactiveBg: Color = when {
        redShiftEnabled && isDarkMode -> Color(0xFF2A0D0C)
        redShiftEnabled && !isDarkMode -> Color(0xFFFFECE6)
        isDarkMode -> Color(0xFF111417)
        else -> Color(0xFFF0F0F0)
    }

    val onSurfaceText: Color = when {
        redShiftEnabled && isDarkMode -> Color(0xFFFFEDE8)
        redShiftEnabled && !isDarkMode -> Color(0xFF3A1B18)
        isDarkMode -> Color.White
        else -> Color(0xFF0F1720)
    }

    // timeline geometry
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val screenWidthDp: Dp = configuration.screenWidthDp.dp
    val screenHeightDp: Dp = configuration.screenHeightDp.dp

    val outerHorizontalPadding = 4.dp
    val contentHorizontalPaddingDp: Dp = 8.dp

    val screenWidthPx: Float = with(density) { screenWidthDp.toPx() }
    val contentHorizontalPaddingPx: Float = with(density) { contentHorizontalPaddingDp.toPx() }

    val visibleHours: Int = 6
    val hourWidthPx: Float = (screenWidthPx - contentHorizontalPaddingPx) / visibleHours.toFloat()
    val hourWidthDp: Dp = with(density) { hourWidthPx.toDp() }
    val centerShiftPx: Float = hourWidthPx / 2f

    var displayZone: ZoneId = ZoneId.systemDefault()
    var nowDisplay: LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(tickMillis), displayZone)

    var dayAnchor by remember { mutableStateOf(LocalDate.now().atStartOfDay().minusHours(24)) }
    LaunchedEffect(tickMillis) {
        displayZone = ZoneId.systemDefault()
        nowDisplay = LocalDateTime.ofInstant(Instant.ofEpochMilli(tickMillis), displayZone)
        dayAnchor = LocalDate.from(nowDisplay).atStartOfDay().minusHours(24)
    }

    val totalHours: Int = 96
    val hours: List<LocalDateTime> = remember(dayAnchor) {
        (0 until totalHours).map { h -> dayAnchor.plusHours(h.toLong()) }
    }

    // lane sizing
    val laneCount = 6
    val laneHeightDp: Dp = 48.dp
    val laneSpacingDp: Dp = 8.dp
    val actionAreaTopOffsetDp: Dp = 40.dp
    val laneHeightPx: Float = with(density) { laneHeightDp.toPx() }
    val laneSpacingPx: Float = with(density) { laneSpacingDp.toPx() }
    val actionAreaTopOffsetPx: Float = with(density) { actionAreaTopOffsetDp.toPx() }
    val laneBlockPx: Float = laneHeightPx + laneSpacingPx

    val totalActionAreaHeightPx: Float = actionAreaTopOffsetPx + laneBlockPx * laneCount
    val totalActionAreaHeightDp: Dp = with(density) { totalActionAreaHeightPx.toDp() }

    val bottomNavHeightDp: Dp = 72.dp
    val bottomBackgroundPaddingDp: Dp = 12.dp
    val bottomBackgroundHeightDp: Dp = bottomNavHeightDp + bottomBackgroundPaddingDp
    val reservedTopSpace: Dp = 160.dp
    val visibleTimelineHeightDp: Dp = (screenHeightDp - reservedTopSpace - bottomBackgroundHeightDp).coerceAtLeast(120.dp)

    fun pxToDp(px: Float): Dp = with(density) { px.toDp() }

    // simple ActionItem generator (placeholder for scheduler)
    data class ActionItem(
        val title: String,
        val start: LocalDateTime,
        val end: LocalDateTime,
        val lane: Int,
        val color: Color
    )

    fun generateActionsForTrip(trip: Trip, now: LocalDateTime): List<ActionItem> {
        val actions = mutableListOf<ActionItem>()
        val outboundArr = trip.outbound.arriveLocal
        val lightStart = outboundArr.plusHours(1)
        actions.add(ActionItem("Get Bright Light", lightStart, lightStart.plusMinutes(30), 0, trip.color.copy(alpha = 0.9f)))
        val sleepStart = if (trip.outbound.arriveLocal.hour >= 20) trip.outbound.arriveLocal.plusHours(2) else trip.outbound.arriveLocal.plusHours(10)
        actions.add(ActionItem("Sleep (target)", sleepStart, sleepStart.plusHours(7), 2, Color(0xFF1E3A8A)))
        actions.add(ActionItem("Avoid Bright Light", outboundArr.plusHours(6), outboundArr.plusHours(7), 3, Color(0xFF9333EA)))
        actions.add(ActionItem("Hydrate / Eat", outboundArr.plusHours(2), outboundArr.plusHours(3), 4, Color(0xFF34D399)))
        actions.add(ActionItem("Light Exercise", outboundArr.plusHours(12), outboundArr.plusHours(12).plusMinutes(30), 5, Color(0xFF10B981)))
        return actions
    }

    // now line pos
    val minutesFromAnchorToNow = ChronoUnit.MINUTES.between(dayAnchor, nowDisplay).toFloat()
    val nowOffsetPx: Float = centerShiftPx + hourWidthPx * (minutesFromAnchorToNow / 60f)
    val nowOffsetDp: Dp = with(density) { nowOffsetPx.toDp() }

    val scrollState = rememberScrollState()
    LaunchedEffect(dayAnchor, nowOffsetPx) {
        val targetPx = max(nowOffsetPx - hourWidthPx, 0f).toInt()
        scrollState.scrollTo(targetPx)
    }

    var activeBottomItem by remember { mutableStateOf("Flight Deck") }

    // ----------------------- Scaffold -----------------------
    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = { Text("JetLag Reset", fontSize = 22.sp, color = onSurfaceText) },
                actions = {
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings", tint = onSurfaceText)
                    }
                },
                colors = TopAppBarDefaults.smallTopAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Color.Transparent
    ) { innerPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(brush = backgroundBrush)
                .padding(innerPadding)
        ) {
            // Profile or Flight Deck view
            if (activeBottomItem == "Profile") {
                ProfileScreen(
                    modifier = Modifier.fillMaxSize(),
                    isDarkMode = isDarkMode,
                    redShiftEnabled = redShiftEnabled,
                    use24Hour = use24Hour,
                    onBack = { activeBottomItem = "Flight Deck" },
                    onToggleDarkMode = onToggleDarkMode,
                    onToggleRedShift = onToggleRedShift,
                    onToggle24Hour = onToggle24Hour,
                    activeTrips = activeTrips,
                    flightLog = flightLog,
                    onEditTrip = { /* TODO */ }
                )
            } else {
                // Main flight deck column
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = outerHorizontalPadding, vertical = 2.dp)) {
                    val tabsScroll = rememberScrollState()
                    val tabYOffset = 8.dp

                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(tabsScroll), verticalAlignment = Alignment.CenterVertically) {
                        if (showNewTripDialog) {
                            NewTripFullQuestionnaire(
                                use24Hour = use24Hour,
                                onDismiss = { showNewTripDialog = false },
                                onCreateTrip = { newTrip ->
                                    // Assign deterministic color & add to activeTrips exactly like before
                                    val assignedColor = PREASSIGNED_COLORS[activeTrips.size % PREASSIGNED_COLORS.size]
                                    val coloredTrip = newTrip.copy(color = assignedColor)
                                    activeTrips.add(coloredTrip)
                                    activeFlightTabIndex = activeTrips.lastIndex
                                    showNewTripDialog = false
                                },
                                airportSearch = { query ->
                                    // Map your AirportRepository results into LocalAirport used by NewTripFullQuestionnaire
                                    // This call is synchronous; AirportRepository.search(...) should be fast or cached.
                                    try {
                                        val safeQ = normalizeQuery(query)
                                        val found: List<Airport> = try {
                                            // reuse the same search signature used elsewhere in this file
                                            AirportRepository.search(ctx, safeQ, 12)
                                        } catch (e: Exception) {
                                            Log.e("FlightDeck", "AirportRepository.search failed", e)
                                            emptyList()
                                        }
                                        found.map { ap ->
                                            // build a LocalAirport representation for the autocomplete
                                            LocalAirport(ap.code, ap.city, ap.timezone ?: "")
                                        }
                                    } catch (t: Throwable) {
                                        Log.e("FlightDeck", "airportSearch mapping failed", t)
                                        emptyList()
                                    }
                                }
                            )
                        }

                        AddTab(
                            overlapOffset = (-12 * (activeTrips.size)).dp,
                            onAdd = { showNewTripDialog = true },
                            inactiveBg = tabInactiveBg,
                            yOffset = tabYOffset,
                            textColor = onSurfaceText
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Main summary surface
                    Surface(
                        modifier = Modifier.fillMaxWidth().zIndex(2f),
                        color = surfaceBg,
                        shape = RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 12.dp, bottomEnd = 12.dp),
                        tonalElevation = 0.dp
                    ) {
                        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
                            if (activeTrips.isEmpty()) {
                                // CTA when no trips
                                Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Welcome to JetLagReset", fontSize = 20.sp, color = onSurfaceText)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Create your first schedule to see the Flight Deck timeline and personalized actions.", color = onSurfaceText.copy(alpha = 0.9f))
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(onClick = { showNewTripDialog = true }) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Create first schedule")
                                    }
                                }
                            } else {
                                // Active trip summary & timeline
                                val trip = activeTrips.getOrNull(activeFlightTabIndex) ?: activeTrips.firstOrNull()
                                if (trip != null) {
                                    displayZone = trip.outbound.destZone
                                    nowDisplay = LocalDateTime.ofInstant(Instant.ofEpochMilli(tickMillis), displayZone)

                                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(text = "Depart — ${trip.outbound.originCity} • ${trip.outbound.departLocal.format(DateTimeFormatter.ofPattern("MMM d • HH:mm"))}", fontSize = 13.sp, color = onSurfaceText.copy(alpha = 0.9f))
                                        Text(text = "Arrive — ${trip.outbound.destCity} • ${trip.outbound.arriveLocal.format(DateTimeFormatter.ofPattern("MMM d • HH:mm"))} (local)", fontSize = 13.sp, color = onSurfaceText.copy(alpha = 0.9f))
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Card(modifier = Modifier.fillMaxWidth().height(120.dp), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = trip.color)) {
                                        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                                            Text(text = "Follow the timeline below for timed light, naps and meals to reduce jet lag.", fontSize = 18.sp, color = Color.White)
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        val zoneLabel = "${trip.outbound.destCity} Time"
                                        val timeText = if (use24Hour) nowDisplay.format(DateTimeFormatter.ofPattern("HH:mm")) else nowDisplay.format(DateTimeFormatter.ofPattern("h:mm a"))
                                        Text(text = "$zoneLabel — $timeText", fontSize = 16.sp, color = onSurfaceText)
                                        Text(text = nowDisplay.format(DateTimeFormatter.ofPattern("MMMM d, yyyy")), fontSize = 16.sp, color = onSurfaceText)
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // TIMELINE
                                    val actionsForTrip = remember(trip) { generateActionsForTrip(trip, nowDisplay) }
                                    val totalWidthPx: Float = hourWidthPx * totalHours
                                    val totalWidthDp: Dp = with(density) { totalWidthPx.toDp() }
                                    val labelRowHeightDp: Dp = 28.dp
                                    val gridLinesHeightDp: Dp = visibleTimelineHeightDp - labelRowHeightDp

                                    Box(modifier = Modifier.fillMaxWidth().height(visibleTimelineHeightDp).horizontalScroll(scrollState)) {
                                        Box(modifier = Modifier.width(totalWidthDp).fillMaxHeight()) {
                                            // Hour labels row
                                            Row(modifier = Modifier.width(totalWidthDp)) {
                                                hours.forEach { hourDt ->
                                                    Box(modifier = Modifier.width(hourWidthDp).height(labelRowHeightDp), contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = if (use24Hour) hourDt.format(DateTimeFormatter.ofPattern("HH:mm")) else hourDt.format(DateTimeFormatter.ofPattern("h a")),
                                                            fontSize = 12.sp,
                                                            color = onSurfaceText.copy(alpha = 0.85f)
                                                        )
                                                    }
                                                }
                                            }

                                            // vertical grid lines
                                            hours.forEachIndexed { idx, _ ->
                                                val lineOffsetPx = centerShiftPx + hourWidthPx * idx.toFloat()
                                                val lineOffsetDp = with(density) { lineOffsetPx.toDp() }
                                                Box(modifier = Modifier.offset(x = lineOffsetDp, y = labelRowHeightDp).width(1.dp).height(gridLinesHeightDp).background(Color.Gray.copy(alpha = 0.12f)))
                                            }

                                            // action bars
                                            actionsForTrip.forEach { action ->
                                                val startMinutes = ChronoUnit.MINUTES.between(dayAnchor, action.start).toFloat()
                                                val durationMinutes = ChronoUnit.MINUTES.between(action.start, action.end).toFloat().coerceAtLeast(5f)
                                                val offsetPx = centerShiftPx + hourWidthPx * (startMinutes / 60f)
                                                val widthPx = hourWidthPx * (durationMinutes / 60f)
                                                val offsetDp = with(density) { offsetPx.toDp() }
                                                val widthDp = with(density) { widthPx.toDp() }
                                                val laneIndex = action.lane.coerceIn(0, laneCount - 1)
                                                val yOffsetDp = pxToDp(actionAreaTopOffsetPx + laneIndex * laneBlockPx)

                                                Card(
                                                    modifier = Modifier.offset(x = offsetDp, y = yOffsetDp).width(widthDp).height(laneHeightDp),
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = CardDefaults.cardColors(containerColor = action.color),
                                                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                                                ) {
                                                    Row(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(Icons.Default.Settings, contentDescription = null, tint = Color.Black.copy(alpha = 0.6f))
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Text(text = action.title, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.Black)
                                                    }
                                                }
                                            }

                                            // now line
                                            Box(modifier = Modifier.offset(x = nowOffsetDp, y = labelRowHeightDp).width(2.dp).height(gridLinesHeightDp).background(if (redShiftEnabled) Color(0xFFAA2B2B) else Color(0xFFCD2626)))
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Spacer(modifier = Modifier.height(bottomNavHeightDp))
                }
            }

            // bottom nav background
            Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(bottomBackgroundHeightDp).zIndex(40f).clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)).background(surfaceBg)) {
                Row(modifier = Modifier.fillMaxWidth().height(bottomNavHeightDp).align(Alignment.Center).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Profile", modifier = Modifier.clickable { activeBottomItem = "Profile" }.padding(8.dp), color = if (activeBottomItem == "Profile") onSurfaceText.copy(alpha = 0.95f) else onSurfaceText)
                    Box(modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(if (activeBottomItem == "Flight Deck") onSurfaceText.copy(alpha = 0.06f) else Color.Transparent).clickable { activeBottomItem = "Flight Deck" }.padding(horizontal = 18.dp, vertical = 10.dp)) {
                        Text(text = "Flight Deck", color = onSurfaceText)
                    }
                    Text(text = "Chat", modifier = Modifier.clickable { activeBottomItem = "Chat" }.padding(8.dp), color = if (activeBottomItem == "Chat") onSurfaceText.copy(alpha = 0.95f) else onSurfaceText)
                }
            }

            // settings dialog
            if (showSettingsDialog) {
                AlertDialog(
                    onDismissRequest = { showSettingsDialog = false },
                    title = { Text("Settings", color = onSurfaceText) },
                    text = {
                        Column {
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Dark mode", color = onSurfaceText)
                                Switch(checked = isDarkMode, onCheckedChange = { onToggleDarkMode() })
                            }
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Red shift (reduce blue light)", color = onSurfaceText)
                                Switch(checked = redShiftEnabled, onCheckedChange = { onToggleRedShift() })
                            }
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("24-hour time", color = onSurfaceText)
                                Switch(checked = use24Hour, onCheckedChange = { onToggle24Hour() })
                            }
                        }
                    },
                    confirmButton = { TextButton(onClick = { showSettingsDialog = false }) { Text("Done", color = onSurfaceText) } },
                    dismissButton = { TextButton(onClick = { showSettingsDialog = false }) { Text("Cancel", color = onSurfaceText) } },
                    containerColor = surfaceBg,
                    properties = DialogProperties()
                )
            }

            // show new-trip dialog only when requested (previously it was always composed)
            if (showNewTripDialog) {
                // pass airportSearch lambda that uses your AirportRepository to return matching airports
                NewTripFullQuestionnaire(
                    use24Hour = use24Hour,
                    onDismiss = { showNewTripDialog = false },
                    onCreateTrip = { newTrip ->
                        // assign deterministic color & add to activeTrips exactly like before
                        val assignedColor = PREASSIGNED_COLORS[activeTrips.size % PREASSIGNED_COLORS.size]
                        val coloredTrip = newTrip.copy(color = assignedColor)
                        activeTrips.add(coloredTrip)
                        activeFlightTabIndex = activeTrips.lastIndex
                        showNewTripDialog = false
                    },
                    airportSearch = { query ->
                        // Map your AirportRepository results into LocalAirport used by NewTripFullQuestionnaire
                        // This call is synchronous; AirportRepository.search(...) should be fast or cached.
                        // If your repository requires IO, consider exposing a cached in-memory search or adapt this lambda accordingly.
                        try {
                            val safeQ = normalizeQuery(query)
                            val found: List<Airport> = try {
                                // reuse the same search signature used elsewhere in this file
                                AirportRepository.search(ctx, safeQ, 12)
                            } catch (e: Exception) {
                                Log.e("FlightDeck", "AirportRepository.search failed", e)
                                emptyList()
                            }
                            // LocalAirport is defined inside NewTripFullQuestionnaire.kt as:
                            // data class LocalAirport(val code: String, val city: String, val timezone: String? = null)
                            // Because both files are in the same package, we can construct instances by using the fully qualified name.
                            found.map { ap ->
                                // build a LocalAirport representation for the autocomplete
                                LocalAirport(ap.code, ap.city, ap.timezone ?: "")
                            }
                        } catch (t: Throwable) {
                            Log.e("FlightDeck", "airportSearch mapping failed", t)
                            emptyList()
                        }
                    }
                )
            }
        }
    }
}

// ------------------- NewTripMultiStepDialog -------------------
@Composable
fun NewTripMultiStepDialog(
    cityOptions: List<Pair<String, ZoneId>>,
    use24Hour: Boolean,
    onDismiss: () -> Unit,
    onCreateTrip: (Trip) -> Unit
) {
    val ctx = LocalContext.current
    var step by remember { mutableStateOf(0) }

    // Step 0: origin
    var originAirport by remember { mutableStateOf<Airport?>(null) }
    var departDate by remember { mutableStateOf(LocalDate.now()) }
    var departTime by remember { mutableStateOf(LocalTime.of(9, 0)) }
    var outboundSeat by remember { mutableStateOf(SeatType.NOT_ASSIGNED) }

    // Step 1: destination
    var destAirport by remember { mutableStateOf<Airport?>(null) }
    var arriveDate by remember { mutableStateOf(LocalDate.now()) }
    var arriveTime by remember { mutableStateOf(LocalTime.of(17, 0)) }

    // Layovers
    val layovers = remember { mutableStateListOf<FlightSegment>() }

    // Optional return (not implemented input UI yet)
    var returnSegment by remember { mutableStateOf<FlightSegment?>(null) }

    // Preferences (subset)
    var preShiftDays by remember { mutableStateOf(0) }
    var planIntensity by remember { mutableStateOf(PlanIntensity.MODERATE) }
    var willingToUseMelatonin by remember { mutableStateOf("Prefer not to take") }

    // Helpers: pickers
    fun showDatePicker(context: Context, initial: LocalDate, onDateSelected: (LocalDate) -> Unit) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.YEAR, initial.year)
        cal.set(Calendar.MONTH, initial.monthValue - 1)
        cal.set(Calendar.DAY_OF_MONTH, initial.dayOfMonth)
        DatePickerDialog(context, { _, y, m, d ->
            onDateSelected(LocalDate.of(y, m + 1, d))
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    fun showTimePicker(context: Context, initial: LocalTime, onTimeSelected: (LocalTime) -> Unit) {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, initial.hour)
        cal.set(Calendar.MINUTE, initial.minute)
        TimePickerDialog(context, { _, hour, minute ->
            onTimeSelected(LocalTime.of(hour, minute))
        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), use24Hour).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create New Trip", fontSize = 18.sp) },
        text = {
            // constrain height so keyboard doesn't move card around
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
                when (step) {
                    0 -> {
                        Text("What city are you flying out of?", fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        AirportAutocompleteSafe(label = "Type city or airport code") { ap ->
                            originAirport = ap
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Departure date")
                                OutlinedButton(onClick = { showDatePicker(ctx, departDate) { departDate = it } }) {
                                    Text(departDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy")))
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Departure time")
                                OutlinedButton(onClick = { showTimePicker(ctx, departTime) { departTime = it } }) {
                                    Text(departTime.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a")))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Seat assigned (outbound)")
                        DropdownSelectorString(
                            options = listOf("Window", "Aisle", "Middle", "Not assigned"),
                            selectedIndex = when (outboundSeat) {
                                SeatType.WINDOW -> 0
                                SeatType.AISLE -> 1
                                SeatType.MIDDLE -> 2
                                else -> 3
                            },
                            onSelected = { idx ->
                                outboundSeat = when (idx) {
                                    0 -> SeatType.WINDOW
                                    1 -> SeatType.AISLE
                                    2 -> SeatType.MIDDLE
                                    else -> SeatType.NOT_ASSIGNED
                                }
                            }
                        )
                    }

                    1 -> {
                        Text("Where are you flying to?", fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        AirportAutocompleteSafe(label = "Type destination city or airport code") { ap ->
                            destAirport = ap
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Arrival date (local)")
                                OutlinedButton(onClick = { showDatePicker(ctx, arriveDate) { arriveDate = it } }) {
                                    Text(arriveDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy")))
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Arrival time (local)")
                                OutlinedButton(onClick = { showTimePicker(ctx, arriveTime) { arriveTime = it } }) {
                                    Text(arriveTime.format(DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a")))
                                }
                            }
                        }
                    }

                    2 -> {
                        Text("Add any layovers en route (optional)", fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(8.dp))

                        if (layovers.isEmpty()) {
                            Text("No layovers added.")
                        } else {
                            LazyColumn {
                                items(layovers) { leg ->
                                    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text("${leg.originCity} → ${leg.destCity}")
                                            Text("Depart: ${leg.departLocal.format(DateTimeFormatter.ofPattern("MMM d • HH:mm"))}")
                                            Text("Arrive: ${leg.arriveLocal.format(DateTimeFormatter.ofPattern("MMM d • HH:mm"))}")
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row {
                            Button(onClick = { /* TODO: add layover UI */ }) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Add layover")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(onClick = { /* TODO: add return flight UI */ }) {
                                Text("Add return flight")
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Divider()
                        Spacer(modifier = Modifier.height(12.dp))
                        Row {
                            Button(onClick = { step = 3 }) {
                                Text("No, that's all my flights — set my preferences")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(onClick = { step = 3 }) {
                                Text("Continue to preferences")
                            }
                        }
                    }

                    3 -> {
                        Text("Preferences & Medical (optional advanced questions)", fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(8.dp))

                        Text("How many days before departure can you start adjusting your schedule?")
                        DropdownSelectorString(options = listOf("0", "1", "2", "3", "4", "5+"), selectedIndex = preShiftDays, onSelected = { preShiftDays = it })
                        Spacer(modifier = Modifier.height(8.dp))

                        Text("Plan intensity")
                        DropdownSelectorString(options = listOf("Relaxed", "Moderate", "Strict"),
                            selectedIndex = when (planIntensity) {
                                PlanIntensity.RELAXED -> 0
                                PlanIntensity.MODERATE -> 1
                                PlanIntensity.STRICT -> 2
                            },
                            onSelected = {
                                planIntensity = when (it) {
                                    0 -> PlanIntensity.RELAXED
                                    1 -> PlanIntensity.MODERATE
                                    else -> PlanIntensity.STRICT
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Text("Willingness to take melatonin")
                        DropdownSelectorString(options = listOf("Yes, willing", "Only with clinician approval", "Prefer not to take", "Already taking melatonin"),
                            selectedIndex = when (willingToUseMelatonin) {
                                "Yes, willing" -> 0
                                "Only with clinician approval" -> 1
                                "Prefer not to take" -> 2
                                else -> 3
                            },
                            onSelected = { idx ->
                                willingToUseMelatonin = listOf("Yes, willing", "Only with clinician approval", "Prefer not to take", "Already taking melatonin")[idx]
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row {
                if (step > 0) TextButton(onClick = { step -= 1 }) { Text("Back") }
                Spacer(modifier = Modifier.width(8.dp))
                when (step) {
                    0 -> TextButton(onClick = {
                        if (originAirport == null) {
                            // could show snackbar; keep simple
                            Log.w("NewTrip", "Select an origin first")
                            return@TextButton
                        }
                        step = 1
                    }) { Text("Next") }

                    1 -> TextButton(onClick = {
                        if (destAirport == null) {
                            Log.w("NewTrip", "Select a destination first")
                            return@TextButton
                        }
                        step = 2
                    }) { Text("Next") }

                    2 -> TextButton(onClick = { step = 3 }) { Text("Next") }

                    3 -> TextButton(onClick = {
                        // final create
                        if (originAirport == null || destAirport == null) {
                            Log.w("NewTrip", "Missing origin/destination")
                            return@TextButton
                        }

                        fun zoneForAirport(ap: Airport): ZoneId {
                            return try {
                                if (ap.timezone.isNotBlank()) ZoneId.of(ap.timezone)
                                else cityOptions.find { it.first.equals(ap.city, ignoreCase = true) }?.second ?: ZoneId.systemDefault()
                            } catch (e: Exception) {
                                ZoneId.systemDefault()
                            }
                        }

                        val originZone = zoneForAirport(originAirport!!)
                        val destZone = zoneForAirport(destAirport!!)

                        val outDepart = LocalDateTime.of(departDate, departTime)
                        val outArrive = LocalDateTime.of(arriveDate, arriveTime)

                        val outboundSegment = FlightSegment(
                            originCity = originAirport!!.city,
                            originZone = originZone,
                            departLocal = outDepart,
                            destCity = destAirport!!.city,
                            destZone = destZone,
                            arriveLocal = outArrive,
                            seat = outboundSeat
                        )

                        val trip = Trip(
                            id = java.util.UUID.randomUUID().toString(),
                            name = "${originAirport!!.city} → ${destAirport!!.city}",
                            outbound = outboundSegment,
                            ret = returnSegment,
                            legs = layovers.toList(),
                            planIntensity = planIntensity,
                            melatoninAllowed = (willingToUseMelatonin == "Yes, willing"),
                            color = Color(0xFF1565C0),
                            completedAndSaved = false
                        )

                        onCreateTrip(trip)
                    }) { Text("Create Trip") }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        properties = DialogProperties()
    )
}

// ------------------- Safe Airport Autocomplete -------------------
/**
 * A safe autocomplete that:
 *  - accepts arbitrary typing (no one-letter limitation)
 *  - normalizes accents and compares case-insensitively
 *  - shows up to [limit] results from AirportRepository.search
 *  - allows tap selection or "Use first" trailing action
 *
 * This version debounces input and performs search on Dispatchers.IO to avoid blocking UI thread.
 */
@Composable
fun AirportAutocompleteSafe(
    label: String,
    limit: Int = 12,
    onSelected: (Airport) -> Unit
) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<Airport>>(emptyList()) }

    // Observe text changes and debounce + search on IO
    LaunchedEffect(Unit) {
        snapshotFlow { text.trim() }
            .debounce(200L)
            .collectLatest { q ->
                if (q.isBlank()) {
                    results = emptyList()
                    expanded = false
                } else {
                    val safeQ = normalizeQuery(q)
                    val found = withContext(Dispatchers.IO) {
                        try {
                            AirportRepository.search(ctx, safeQ, limit)
                        } catch (e: Exception) {
                            Log.e("AirportAutocompleteSafe", "search failed", e)
                            emptyList<Airport>()
                        }
                    }
                    results = found
                    expanded = q.isNotBlank() && found.isNotEmpty()
                }
            }
    }

    Column {
        OutlinedTextField(
            value = text,
            onValueChange = { v ->
                text = v
                // expanded state will be updated by the debounced collector
                if (v.isBlank()) expanded = false
            },
            label = { Text(label) },
            singleLine = true,
            trailingIcon = {
                if (text.isNotBlank() && results.isNotEmpty()) {
                    TextButton(onClick = {
                        val first = results.firstOrNull()
                        if (first != null) {
                            text = "${first.code} — ${first.city}"
                            expanded = false
                            onSelected(first)
                        }
                    }) {
                        Text("Use first")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        // Suggestions list (card)
        if (expanded && results.isNotEmpty()) {
            Card(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    results.forEach { ap ->
                        AirportSuggestionRowSafe(airport = ap, onClick = {
                            text = "${ap.code} — ${ap.city}"
                            expanded = false
                            onSelected(ap)
                        })
                    }
                }
            }
        } else if (expanded && text.isNotBlank() && results.isEmpty()) {
            // show "no matches" message but don't crash
            Card(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
                Box(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    Text("No matches", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun AirportSuggestionRowSafe(airport: Airport, onClick: () -> Unit) {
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

private fun normalizeQuery(s: String): String {
    // remove diacritics and trim
    val normalized = Normalizer.normalize(s, Normalizer.Form.NFD).replace("\\p{M}".toRegex(), "")
    return normalized.trim()
}

// ------------------- Simple dropdown helpers -------------------
@Composable
fun DropdownSelectorString(options: List<String>, selectedIndex: Int, onSelected: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(options.getOrNull(selectedIndex) ?: "")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { idx, opt ->
                DropdownMenuItem(text = { Text(opt) }, onClick = {
                    onSelected(idx)
                    expanded = false
                })
            }
        }
    }
}

@Composable
fun DropdownSelectorInt(options: List<Int>, selectedIndex: Int, onSelected: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(options.getOrNull(selectedIndex)?.toString() ?: "")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { idx, opt ->
                DropdownMenuItem(text = { Text(opt.toString()) }, onClick = {
                    onSelected(opt)
                    expanded = false
                })
            }
        }
    }
}

// ------------------- Tabs -------------------
@Composable
fun ConnectedTab(
    title: String,
    isActive: Boolean,
    onClick: () -> Unit,
    overlapOffset: Dp = 0.dp,
    yOffset: Dp = 12.dp,
    z: Float = 1f,
    activeBg: Color,
    inactiveBg: Color,
    fixedMinWidth: Dp = 220.dp,
    textColor: Color = Color.Black
) {
    val shape = if (isActive) RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 0.dp, bottomEnd = 0.dp) else RoundedCornerShape(10.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Card(
        shape = shape,
        modifier = Modifier
            .offset(x = overlapOffset, y = yOffset)
            .zIndex(z)
            .padding(end = 8.dp)
            .height(48.dp)
            .widthIn(min = fixedMinWidth),
        colors = CardDefaults.cardColors(containerColor = if (isActive) activeBg else inactiveBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxSize().clickable(indication = null, interactionSource = interactionSource) { onClick() }.padding(start = 18.dp, end = 12.dp)) {
            Text(text = title, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun AddTab(
    overlapOffset: Dp = 0.dp,
    onAdd: () -> Unit,
    inactiveBg: Color,
    yOffset: Dp = 12.dp,
    textColor: Color = Color.Black
) {
    val interactionSource = remember { MutableInteractionSource() }
    Card(shape = RoundedCornerShape(10.dp), modifier = Modifier.offset(x = overlapOffset, y = yOffset).padding(end = 8.dp).height(48.dp).widthIn(min = 140.dp).zIndex(1f),
        colors = CardDefaults.cardColors(containerColor = inactiveBg), elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
        Box(modifier = Modifier.fillMaxSize().clickable(indication = null, interactionSource = interactionSource) { onAdd() }, contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Add, contentDescription = "Add", modifier = Modifier.size(18.dp), tint = textColor)
                Spacer(modifier = Modifier.width(6.dp))
                Text("New Trip", color = textColor)
            }
        }
    }
}