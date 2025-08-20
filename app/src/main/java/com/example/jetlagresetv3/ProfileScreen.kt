package com.example.jetlagresetv3.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.threeten.bp.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    isDarkMode: Boolean = false,
    redShiftEnabled: Boolean = false,
    use24Hour: Boolean = false,
    onBack: () -> Unit = {},
    onToggleDarkMode: () -> Unit = {},
    onToggleRedShift: () -> Unit = {},
    onToggle24Hour: () -> Unit = {},
    activeTrips: MutableList<Trip> = mutableListOf(),
    flightLog: MutableList<Trip> = mutableListOf(),
    onEditTrip: (Trip) -> Unit = {}
) {
    val context = LocalContext.current

    // Local UI state for profile
    var name by remember { mutableStateOf("Add your name") }
    var email by remember { mutableStateOf("example@example.com") }
    var profilePhotoUri by remember { mutableStateOf<Uri?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showPackingList by remember { mutableStateOf(false) }
    var showDevicePermissions by remember { mutableStateOf(false) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { profilePhotoUri = it }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Profile", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("Back", color = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            item {
                // Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.LightGray),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("P", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(email, fontSize = 14.sp, color = Color.Gray)
                    }
                    TextButton(onClick = { showEditDialog = true }) { Text("Edit") }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Settings buttons / quick actions
                SettingsButton("Update Flight Details") {
                    Toast.makeText(context, "Update Flight Details clicked", Toast.LENGTH_SHORT).show()
                }
                SettingsButton("My Preferences") { showPackingList = true }

                // 24-hour toggle displayed inline with preferences
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Use 24-Hour Time")
                    Switch(checked = use24Hour, onCheckedChange = { onToggle24Hour() })
                }

                SettingsButton("Connect to Calendar") {
                    Toast.makeText(context, "Connect to Calendar clicked", Toast.LENGTH_SHORT).show()
                }
                SettingsButton("Device Permissions") { showDevicePermissions = true }

                Spacer(modifier = Modifier.height(24.dp))

                // Flight Log (completed trips)
                Text("Flight Log", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(8.dp))
                if (flightLog.isEmpty()) {
                    Text("No completed trips yet. Complete trips from the Flight Deck to save them here.", color = Color.Gray)
                } else {
                    flightLog.forEach { savedTrip ->
                        Card(modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(savedTrip.name, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Out: ${savedTrip.outbound.originCity} → ${savedTrip.outbound.destCity} on ${savedTrip.outbound.departLocal.format(DateTimeFormatter.ofPattern("MMM d"))}",
                                        fontSize = 12.sp, color = Color.Gray
                                    )
                                }
                                TextButton(onClick = {
                                    // Optionally share or export
                                    Toast.makeText(context, "Export plan clicked (not implemented)", Toast.LENGTH_SHORT).show()
                                }) {
                                    Text("Export")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Active Trips (editable)
                Text("Active Trips", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(8.dp))
                if (activeTrips.isEmpty()) {
                    Text("No active trips. Create a new trip in Flight Deck.", color = Color.Gray)
                } else {
                    activeTrips.forEach { trip ->
                        Card(modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clickable { /* open details / edit */ onEditTrip(trip) },
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(trip.name, fontWeight = FontWeight.Bold)
                                    Text(
                                        "Out: ${trip.outbound.originCity} → ${trip.outbound.destCity} on ${trip.outbound.departLocal.format(DateTimeFormatter.ofPattern("MMM d"))}",
                                        fontSize = 12.sp, color = Color.Gray
                                    )
                                }
                                Row {
                                    TextButton(onClick = { onEditTrip(trip) }) {
                                        Text("Edit")
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Privacy & Legal
                Text("Privacy & Legal", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Privacy Policy",
                    modifier = Modifier.clickable {
                        Toast.makeText(context, "Privacy Policy clicked", Toast.LENGTH_SHORT).show()
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Terms of Use",
                    modifier = Modifier.clickable {
                        Toast.makeText(context, "Terms of Use clicked", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }

    // Edit dialog for profile basic info
    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Profile") },
            text = {
                Column {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") })
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") })
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = { imagePickerLauncher.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Change Profile Photo")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showEditDialog = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } }
        )
    }

    // Packing list dialog
    if (showPackingList) {
        var packingItems by remember { mutableStateOf(mutableListOf("Passport", "Phone charger", "Sleep mask")) }
        var newItem by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showPackingList = false },
            title = { Text("Packing List") },
            text = {
                Column {
                    packingItems.forEachIndexed { index, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item)
                            TextButton(onClick = {
                                packingItems = packingItems.toMutableList().apply { removeAt(index) }
                            }) { Text("Remove") }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(value = newItem, onValueChange = { newItem = it }, label = { Text("Add new item") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newItem.isNotBlank()) {
                        packingItems = packingItems.toMutableList().apply { add(newItem) }
                        newItem = ""
                    }
                }) { Text("Add Item") }
            },
            dismissButton = { TextButton(onClick = { showPackingList = false }) { Text("Close") } }
        )
    }

    // Device Permissions dialog
    if (showDevicePermissions) {
        AlertDialog(
            onDismissRequest = { showDevicePermissions = false },
            title = { Text("Device Permissions") },
            text = {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Dark Mode")
                        Switch(checked = isDarkMode, onCheckedChange = { onToggleDarkMode() })
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Red Shift")
                        Switch(checked = redShiftEnabled, onCheckedChange = { onToggleRedShift() })
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDevicePermissions = false }) { Text("Done") } }
        )
    }
}

@Composable
fun SettingsButton(text: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text, fontSize = 16.sp)
        }
    }
}