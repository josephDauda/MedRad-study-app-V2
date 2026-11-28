package com.example.ui.admin

import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.UserEntity
import com.example.ui.viewmodel.AdminViewModel
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun AdminTutorManagementScreen(adminViewModel: AdminViewModel, currentUser: UserEntity) {
    val primary = currentUser.email.equals("admin@medrad.edu.ng", ignoreCase = true) || currentUser.adminRole == "PRIMARY"
    var tutorRows by remember { mutableStateOf(listOf<JSONObject>()) }
    var bookingRows by remember { mutableStateOf(listOf<JSONObject>()) }
    var loading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var assignEmail by remember { mutableStateOf("") }
    var bookingFilter by remember { mutableStateOf("ALL") }
    var tutorSearch by remember { mutableStateOf("") }
    var tutorStatusFilter by remember { mutableStateOf("ALL") }
    var confirmRemove by remember { mutableStateOf<JSONObject?>(null) }
    var cancelBooking by remember { mutableStateOf<JSONObject?>(null) }
    var cancelReason by remember { mutableStateOf("") }
    var markRefunded by remember { mutableStateOf(false) }

    fun parseRows(raw: String): List<JSONObject> {
        val root = JSONObject(raw)
        val array = root.optJSONArray("data") ?: JSONArray()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it) }
    }
    fun reload() {
        loading = true
        adminViewModel.tutorAdminRequest("admin_list_tutors") { result ->
            result.onSuccess { raw -> tutorRows = runCatching { parseRows(raw) }.getOrDefault(emptyList()) }
                .onFailure { message = it.message ?: "Could not load tutors." }
            loading = false
        }
        val payload = JSONObject().apply { if (bookingFilter != "ALL") put("bookingStatus", bookingFilter) }
        adminViewModel.tutorAdminRequest("admin_list_bookings", payload) { result ->
            result.onSuccess { raw -> bookingRows = runCatching { parseRows(raw) }.getOrDefault(emptyList()) }
                .onFailure { message = it.message ?: "Could not load bookings." }
        }
    }
    val filteredTutors = tutorRows.filter { tutor ->
        val search = tutorSearch.trim()
        val name = tutor.optString("display_name", tutor.optString("user_email"))
        val email = tutor.optString("user_email")
        val status = tutor.optString("listing_status", "PENDING")
        (search.isBlank() || name.contains(search, ignoreCase = true) || email.contains(search, ignoreCase = true)) &&
            (tutorStatusFilter == "ALL" || status.equals(tutorStatusFilter, ignoreCase = true))
    }
    LaunchedEffect(bookingFilter) { reload() }

    fun act(action: String, payload: JSONObject, successText: String) {
        busy = true
        message = ""
        adminViewModel.tutorAdminRequest(action, payload) { result ->
            result.onSuccess { message = successText; reload() }
                .onFailure { message = it.message ?: "Action failed." }
            busy = false
        }
    }

    if (!primary) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Primary Administrator access required", style = MaterialTheme.typography.titleMedium)
                Text("Tutor assignment and booking moderation are restricted by server authorization.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Tutor Governance", style = MaterialTheme.typography.titleLarge)
                Text("Assign tutors, review listings and oversee booking requests.", style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(assignEmail, { assignEmail = it }, modifier = Modifier.weight(1f), label = { Text("Registered student email") }, singleLine = true)
                    Button(enabled = !busy && assignEmail.contains("@"), onClick = {
                        act("admin_assign_tutor", JSONObject().put("targetEmail", assignEmail.trim()), "Tutor assigned.")
                        assignEmail = ""
                    }, modifier = Modifier.padding(start = 6.dp)) { Icon(Icons.Default.PersonAdd, contentDescription = "Assign tutor") }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Tutors ${tutorRows.size} • Bookings ${bookingRows.size}", style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { reload() }, enabled = !loading) { Icon(Icons.Default.Refresh, contentDescription = null); Text("Refresh") }
        }
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("ALL", "REQUESTED", "CONFIRMED", "COMPLETED", "CANCELLED")) { status ->
                    FilterChip(selected = bookingFilter == status, onClick = { bookingFilter = status }, label = { Text(status) })
                }
            }
        }
        if (loading) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) { CircularProgressIndicator(); Text("Loading admin records…") }
        } else {
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Tutor listings", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(tutorSearch, { tutorSearch = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Search tutors by name or email") }, singleLine = true)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("ALL", "PENDING", "ACTIVE", "SUSPENDED")) { state ->
                                FilterChip(selected = tutorStatusFilter == state, onClick = { tutorStatusFilter = state }, label = { Text(state) })
                            }
                        }
                    }
                }
                items(filteredTutors) { tutor ->
                    val id = tutor.optString("id")
                    val name = tutor.optString("display_name", tutor.optString("user_email", "Tutor"))
                    val email = tutor.optString("user_email")
                    val status = tutor.optString("listing_status", "PENDING")
                    Card {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(name, style = MaterialTheme.typography.titleSmall)
                            Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${tutor.optString("academic_level")} • ${status.replace('_', ' ')}", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Button(enabled = !busy && tutor.optBoolean("profile_completed") && status != "SUSPENDED", onClick = {
                                    act("admin_set_listing_activation", JSONObject().put("tutorProfileId", id).put("activate", status != "ACTIVE"), if (status == "ACTIVE") "Tutor listing paused." else "Tutor listing activated.")
                                }) { Icon(Icons.Default.CheckCircle, contentDescription = null); Text(if (status == "ACTIVE") "Pause" else "Activate") }
                                OutlinedButton(enabled = !busy, onClick = {
                                    act("admin_suspend_tutor", JSONObject().put("tutorProfileId", id).put("suspend", status != "SUSPENDED"), if (status == "SUSPENDED") "Tutor unsuspended." else "Tutor suspended.")
                                }) { Icon(Icons.Default.Block, contentDescription = null); Text(if (status == "SUSPENDED") "Unsuspend" else "Suspend") }
                                OutlinedButton(enabled = !busy, onClick = { confirmRemove = tutor }) { Icon(Icons.Default.Delete, contentDescription = null); Text("Remove") }
                            }
                        }
                    }
                }
                if (filteredTutors.isEmpty()) item { Text("No tutors match these filters.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(12.dp)) }
                item { Spacer(Modifier.height(6.dp)); Text("Booking management", style = MaterialTheme.typography.titleMedium) }
                items(bookingRows) { booking ->
                    val id = booking.optString("id")
                    Card {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(booking.optString("student_name", booking.optString("student_email", "Student")), style = MaterialTheme.typography.titleSmall)
                            Text("Tutor: ${booking.optString("tutor_name", booking.optString("tutor_email", "—"))}", style = MaterialTheme.typography.bodySmall)
                            Text("${booking.optString("course_or_topic", booking.optString("topic", "Topic unspecified"))} • ${booking.optString("booking_status")}", style = MaterialTheme.typography.bodySmall)
                            Text("Date: ${booking.optString("session_date")} • ${booking.optString("start_time")} • ${booking.optString("duration_hours")}h", style = MaterialTheme.typography.labelSmall)
                            if (booking.optString("booking_status") !in listOf("CANCELLED", "COMPLETED")) {
                                OutlinedButton(enabled = !busy, onClick = { cancelBooking = booking }) { Text("Cancel booking") }
                            }
                        }
                    }
                }
                if (tutorRows.isEmpty() && bookingRows.isEmpty()) item { Text("No tutor or booking records returned yet.", modifier = Modifier.padding(16.dp)) }
            }
        }
    }

    confirmRemove?.let { tutor ->
        AlertDialog(onDismissRequest = { confirmRemove = null }, title = { Text("Remove tutor listing?") },
            text = { Text("Remove ${tutor.optString("display_name", tutor.optString("user_email"))} from the tutor directory? This removes the tutor profile only, not the student's account.") },
            confirmButton = { TextButton(onClick = { act("admin_remove_tutor", JSONObject().put("tutorProfileId", tutor.optString("id")), "Tutor profile removed."); confirmRemove = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirmRemove = null }) { Text("Keep") } })
    }
    cancelBooking?.let { booking ->
        AlertDialog(onDismissRequest = { cancelBooking = null }, title = { Text("Cancel booking") },
            text = { Column { OutlinedTextField(cancelReason, { cancelReason = it }, label = { Text("Reason") }); Text("Mark refund processed only after verifying the payment/refund.", style = MaterialTheme.typography.bodySmall); Row(verticalAlignment = Alignment.CenterVertically) { Text("Refund processed"); Switch(checked = markRefunded, onCheckedChange = { markRefunded = it }) } } },
            confirmButton = { TextButton(onClick = { act("admin_cancel_booking", JSONObject().put("bookingId", booking.optString("id")).put("cancellationReason", cancelReason).put("markRefunded", markRefunded), "Booking cancelled."); cancelBooking = null; cancelReason = ""; markRefunded = false }) { Text("Confirm cancellation") } },
            dismissButton = { TextButton(onClick = { cancelBooking = null }) { Text("Dismiss") } })
    }
}
