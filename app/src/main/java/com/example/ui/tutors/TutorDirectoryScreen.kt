package com.example.ui.tutors

import android.util.Base64
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.supabase.SupabaseClient
import com.example.ui.components.SkeletonBlock
import com.example.ui.theme.AcademicNavy
import com.example.ui.theme.MedicalTeal
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private data class Tutor(
    val id: String, val name: String, val level: String, val degree: String,
    val specialty: String, val bio: String, val avatar: String?, val hours: Double, val status: String
)
private data class BankDetails(val tutorName: String, val bank: String, val accountName: String, val accountNumber: String, val fee: Int)

private const val TUTOR_RATE = 500
private const val RECEIPT_LIMIT = 5 * 1024 * 1024

private fun JSONObject.optTutorBooking(key: String, fallback: String = "") = optString(key, fallback).let { if (it == "null") fallback else it }
@Composable private fun tutorStatusColor(status: String) = when(status.uppercase()) {
    "AVAILABLE", "CONFIRMED", "COMPLETED", "ACKNOWLEDGED_BY_TUTOR" -> MedicalTeal
    "CANCELLED", "UNAVAILABLE", "REFUNDED" -> MaterialTheme.colorScheme.error
    else -> WarningAmber
}

@Composable
fun TutorDirectoryScreen(client: SupabaseClient) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tutors by remember { mutableStateOf(emptyList<Tutor>()) }
    var bookings by remember { mutableStateOf(emptyList<JSONObject>()) }
    var loadingDirectory by remember { mutableStateOf(true) }
    var loadingBookings by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var availabilityFilter by remember { mutableStateOf("ALL") }
    var activeTab by remember { mutableStateOf(0) }
    var bookingFilter by remember { mutableStateOf("ALL") }
    var selectedTutor by remember { mutableStateOf<Tutor?>(null) }
    var bookTutor by remember { mutableStateOf<Tutor?>(null) }
    var bankDetails by remember { mutableStateOf<BankDetails?>(null) }
    var bankBookingId by remember { mutableStateOf<String?>(null) }
    var bankLoadingId by remember { mutableStateOf<String?>(null) }
    var receiptBooking by remember { mutableStateOf<JSONObject?>(null) }
    var receiptReference by remember { mutableStateOf("") }
    var receiptNote by remember { mutableStateOf("") }
    var receiptUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var receiptName by remember { mutableStateOf("") }
    var receiptMime by remember { mutableStateOf("") }
    var receiptBusy by remember { mutableStateOf(false) }
    var cancelBooking by remember { mutableStateOf<JSONObject?>(null) }
    var cancelReason by remember { mutableStateOf("") }
    var actionBusy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            if (mime !in listOf("image/jpeg", "image/png", "image/webp", "application/pdf")) {
                notice = "Receipt must be a JPG, PNG, WebP image or PDF."
                receiptUri = null; receiptName = ""; receiptMime = ""
            } else {
                receiptUri = uri; receiptMime = mime
                receiptName = uri.lastPathSegment?.substringAfterLast('/') ?: "payment-receipt"
            }
        }
    }

    suspend fun request(action: String, payload: JSONObject = JSONObject()): JSONObject {
        val raw = client.tutorApiRequest(action, payload).getOrElse { throw it }.let { JSONObject(it) }
        if (!raw.optBoolean("ok")) throw IllegalStateException(raw.optString("error", "Tutor Booking request failed"))
        return raw
    }

    suspend fun loadDirectory() {
        loadingDirectory = true; error = null
        try {
            val rows = JSONArray(client.restGet("tutor_directory_public?select=id,display_name,academic_level,class_of_degree,specializations,bio,avatar_url,daily_available_hours,availability_status&order=display_name.asc&limit=100").getOrElse { throw it })
            tutors = (0 until rows.length()).mapNotNull { idx ->
                val r = rows.optJSONObject(idx) ?: return@mapNotNull null
                Tutor(r.optString("id"), r.optString("display_name").ifBlank { "Tutor" }, r.optString("academic_level"), r.optString("class_of_degree"), r.optString("specializations"), r.optString("bio"), r.optString("avatar_url").takeIf { it.startsWith("https://") }, r.optDouble("daily_available_hours", 2.0), r.optString("availability_status", "AVAILABLE"))
            }
        } catch (e: Exception) { error = e.message ?: "Unable to load tutor directory." }
        finally { loadingDirectory = false }
    }
    suspend fun loadBookings() {
        loadingBookings = true
        try {
            val envelope = request("student_list_bookings")
            bookings = envelope.optJSONArray("data")?.let { arr -> (0 until arr.length()).mapNotNull { arr.optJSONObject(it) } } ?: emptyList()
        } catch (e: Exception) { notice = e.message ?: "Unable to load your bookings." }
        finally { loadingBookings = false }
    }
    suspend fun createBooking(tutor: Tutor, course: String, topic: String, hours: Int, date: String, time: String, location: String, notes: String) {
        actionBusy = true
        try {
            val payload = JSONObject().put("tutorProfileId", tutor.id).put("courseCode", course.trim()).put("topic", topic.trim()).put("hours", hours).put("preferredDate", date).put("preferredTime", time.trim()).put("preferredLocation", location.trim()).put("notes", notes.trim())
            val envelope = request("student_create_booking", payload)
            val data = envelope.optJSONObject("data") ?: JSONObject()
            notice = null
            bookTutor = null
            activeTab = 1
            loadBookings()
            notice = "Booking request submitted. Open My Bookings to view payment details."
        } catch (e: Exception) { notice = e.message ?: "Unable to create booking." }
        finally { actionBusy = false }
    }
    suspend fun loadBankDetails(id: String) {
        bankLoadingId = id
        try {
            val envelope = request("student_get_booking_bank_details", JSONObject().put("bookingId", id))
            val d = envelope.optJSONObject("data") ?: JSONObject()
            bankDetails = BankDetails(d.optString("tutorName"), d.optString("bankName"), d.optString("accountName"), d.optString("accountNumber"), d.optInt("totalFee"))
            bankBookingId = id
        } catch (e: Exception) { notice = e.message ?: "Unable to load bank details." }
        finally { bankLoadingId = null }
    }
    suspend fun cancelBooking(b: JSONObject, reason: String) {
        actionBusy = true
        try {
            val envelope = request("student_cancel_booking", JSONObject().put("bookingId", b.optString("id")).put("cancellationReason", reason))
            val d = envelope.optJSONObject("data") ?: JSONObject()
            bookings = bookings.map { if (it.optString("id") == d.optString("id")) d else it }
            notice = "Booking cancelled."
            cancelBooking = null
        } catch (e: Exception) { notice = e.message ?: "Cancellation failed." }
        finally { actionBusy = false }
    }
    suspend fun submitReceipt() {
        val b = receiptBooking ?: return
        actionBusy = true
        try {
            var upload: JSONObject? = null
            receiptUri?.let { uri ->
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("Could not read receipt file.")
                if (bytes.isEmpty() || bytes.size > RECEIPT_LIMIT) throw IllegalStateException("Receipt must be under 5 MB.")
                upload = JSONObject().put("fileName", receiptName).put("mimeType", receiptMime).put("base64Data", Base64.encodeToString(bytes, Base64.NO_WRAP))
            }
            val payload = JSONObject().put("bookingId", b.optString("id")).put("paymentReference", receiptReference.trim()).put("receiptNote", receiptNote.trim())
            if (upload != null) payload.put("receiptUpload", upload)
            val envelope = request("student_submit_receipt", payload)
            val d = envelope.optJSONObject("data") ?: JSONObject()
            bookings = bookings.map { if (it.optString("id") == d.optString("id")) d else it }
            receiptBooking = null; receiptUri = null; receiptName = ""; receiptReference = ""; receiptNote = ""
            notice = "Payment evidence submitted. Your tutor will review it."
        } catch (e: Exception) { notice = e.message ?: "Unable to submit payment evidence." }
        finally { actionBusy = false }
    }

    LaunchedEffect(Unit) { loadDirectory() }

    val filteredBookings = bookings.filter { b -> when(bookingFilter) { "ACTIVE" -> b.optString("booking_status") !in listOf("COMPLETED", "CANCELLED"); "COMPLETED" -> b.optString("booking_status") == "COMPLETED"; "CANCELLED" -> b.optString("booking_status") == "CANCELLED"; else -> true } }
    val filtered = tutors.filter { tutor ->
        val q = query.trim()
        (q.isBlank() || listOf(tutor.name, tutor.level, tutor.degree, tutor.specialty, tutor.bio).any { it.contains(q, true) }) &&
        (availabilityFilter == "ALL" || tutor.status.equals(availabilityFilter, true))
    }

    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TutorBrandIcon { Icon(Icons.Default.School, null, tint = androidx.compose.ui.graphics.Color.White) }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("PEER LEARNING", color = MedicalTeal, fontSize = 10.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.Bold)
                    Text("Tutor Booking", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { scope.launch { if (activeTab == 0) loadDirectory() else loadBookings() } }) { Icon(Icons.Default.Refresh, "Refresh", tint = MedicalTeal) }
            }
            Text("Book verified peer tutors at ₦500/hour. Arrange your session, pay by transfer, and submit receipt evidence.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 5.dp))
            Spacer(Modifier.height(12.dp))
            TabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Find a Tutor") }, icon = { Icon(Icons.Default.School, null) })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1; scope.launch { loadBookings() } }, text = { Text("My Bookings") }, icon = { Icon(Icons.Default.CalendarToday, null) })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Tutor Workspace") }, icon = { Icon(Icons.Default.AccountBalance, null) })
            }
        }
        if (activeTab == 0) {
            item {
                OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp), placeholder = { Text("Search tutor, level, specialty…") }, leadingIcon = { Icon(Icons.Default.Search, null) }, trailingIcon = { if (query.isNotBlank()) IconButton(onClick = { query = "" }) { Icon(Icons.Default.Close, "Clear") } })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) { listOf("ALL", "AVAILABLE", "BUSY").forEach { s -> FilterChip(selected = availabilityFilter == s, onClick = { availabilityFilter = s }, label = { Text(s.lowercase().replaceFirstChar { it.uppercase() }) }) } }
            }
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = AcademicNavy)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Text("Peer Tutoring & Mentorship", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold); Text("Request a session • ₦500/hour • Direct transfer", color = androidx.compose.ui.graphics.Color.White.copy(alpha = .8f), style = MaterialTheme.typography.bodySmall) }
                        Icon(Icons.Default.School, null, tint = WarningAmber, modifier = Modifier.size(30.dp))
                    }
                }
            }
            item { Row(verticalAlignment = Alignment.CenterVertically) { Text("Tutor Directory", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Spacer(Modifier.weight(1f)); Text("${filtered.size} tutors", color = MedicalTeal, style = MaterialTheme.typography.labelMedium) } }
            if (loadingDirectory) items(3) { TutorSkeletonCard() }
            else if (error != null) item { Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(error!!, color = MaterialTheme.colorScheme.error); Button(onClick = { scope.launch { loadDirectory() } }) { Text("Retry") } } }
            else if (filtered.isEmpty()) item { TutorEmptyCard(query.isNotBlank() || availabilityFilter != "ALL") }
            else items(filtered, key = { it.id }) { tutor ->
                TutorBookingCard(tutor, onDetails = { selectedTutor = tutor }, onBook = { bookTutor = tutor })
            }
        } else if (activeTab == 1) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) { Text("Your sessions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold); Spacer(Modifier.weight(1f)); OutlinedButton(onClick = { scope.launch { loadBookings() } }, enabled = !loadingBookings) { Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp)); Text("Refresh") } }
            }
            item { Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) { listOf("ALL", "ACTIVE", "COMPLETED", "CANCELLED").forEach { f -> FilterChip(selected = bookingFilter == f, onClick = { bookingFilter = f }, label = { Text(f.lowercase().replaceFirstChar { it.uppercase() }) }) } } }
            if (loadingBookings) items(3) { BookingSkeletonCard() }
            else if (bookings.isEmpty()) item { Card { Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.CalendarToday, null, tint = MedicalTeal, modifier = Modifier.size(34.dp)); Text("No Tutor Bookings Yet", fontWeight = FontWeight.Bold); Text("Browse tutors and request a session.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Button(onClick = { activeTab = 0 }, modifier = Modifier.padding(top = 8.dp)) { Text("Browse Tutors") } } } }
            else items(filteredBookings, key = { it.optString("id") }) { b -> StudentBookingCard(b, bankLoadingId == b.optString("id"), onBank = { scope.launch { loadBankDetails(b.optString("id")) } }, onReceipt = { receiptBooking = b }, onCancel = { cancelBooking = b }) }
        } else {
            item { TutorWorkspaceScreen(client) }
        }
    }

    notice?.let { msg -> AlertDialog(onDismissRequest = { notice = null }, title = { Text("Tutor Booking") }, text = { Text(msg) }, confirmButton = { TextButton(onClick = { notice = null }) { Text("OK") } }) }

    selectedTutor?.let { t -> AlertDialog(onDismissRequest = { selectedTutor = null }, title = { Text(t.name) }, text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) { TutorProfileHeader(t); if(t.bio.isNotBlank()) Text(t.bio); if(t.specialty.isNotBlank()) Text("Specializations: ${t.specialty}"); Text("Daily availability: ${t.hours} hours"); Text("Session rate: ₦500/hour", fontWeight = FontWeight.Bold) } }, confirmButton = { TextButton(enabled = t.status.uppercase() != "UNAVAILABLE", onClick = { selectedTutor = null; bookTutor = t }) { Text("Book Session") } }, dismissButton = { TextButton(onClick = { selectedTutor = null }) { Text("Close") } }) }

    bookTutor?.let { t -> BookingRequestDialog(t, actionBusy, onDismiss = { if(!actionBusy) bookTutor = null }, onSubmit = { course, topic, hours, date, time, location, notes -> scope.launch { createBooking(t, course, topic, hours, date, time, location, notes) } }) }

    bankDetails?.let { d -> AlertDialog(onDismissRequest = { bankDetails = null; bankBookingId = null }, title = { Text("Transfer Details") }, text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("Transfer only the amount shown for your booking.", style = MaterialTheme.typography.bodySmall); BankDetailRow("Bank", d.bank); BankDetailRow("Account name", d.accountName); Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Account number", style = MaterialTheme.typography.labelSmall); Text(d.accountNumber, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }; IconButton(onClick = { val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager; clipboard.setPrimaryClip(ClipData.newPlainText("Tutor account", d.accountNumber)); notice = "Account number copied." }) { Icon(Icons.Default.ContentCopy, "Copy account number") } }; Text("Booking total: ₦${d.fee}", color = MedicalTeal, fontWeight = FontWeight.Bold); Text("After transfer, submit your receipt in My Bookings.", style = MaterialTheme.typography.bodySmall) } }, confirmButton = { TextButton(onClick = { bankDetails = null; bankBookingId = null }) { Text("Done") } }) }

    receiptBooking?.let { b -> AlertDialog(onDismissRequest = { if(!actionBusy) receiptBooking = null }, title = { Text("Submit Payment Evidence") }, text = { Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("${b.optString("course_code")} • ₦${b.optInt("total_fee")}", fontWeight = FontWeight.Bold); OutlinedTextField(receiptReference, { receiptReference = it }, label = { Text("Transfer reference (optional)") }, singleLine = true); OutlinedTextField(receiptNote, { receiptNote = it }, label = { Text("Receipt note (optional)") }, minLines = 2); OutlinedButton(onClick = { receiptPicker.launch("*/*") }) { Icon(Icons.Default.UploadFile, null); Text("Choose receipt (JPG/PNG/WebP/PDF)") }; if(receiptName.isNotBlank()) Text("Attached: $receiptName"); Text("You must provide a reference, note, or receipt file.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }, confirmButton = { Button(onClick = { scope.launch { submitReceipt() } }, enabled = !actionBusy && (b.optString("booking_status") == "RECEIPT_SENT" || receiptReference.isNotBlank() || receiptNote.isNotBlank() || receiptUri != null)) { Text(if(actionBusy) "Submitting…" else if(b.optString("booking_status") == "RECEIPT_SENT") "Finalize Receipt" else "Submit Evidence") } }, dismissButton = { TextButton(onClick = { receiptBooking = null }) { Text("Cancel") } }) }

    cancelBooking?.let { b -> AlertDialog(onDismissRequest = { if(!actionBusy) cancelBooking = null }, title = { Text("Cancel booking?") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("${b.optString("course_code")} — ${b.optString("topic")}"); OutlinedTextField(cancelReason, { cancelReason = it }, label = { Text("Reason (optional)") }, minLines = 2) } }, confirmButton = { Button(onClick = { scope.launch { cancelBooking(b, cancelReason) } }, enabled = !actionBusy) { Text(if(actionBusy) "Cancelling…" else "Confirm Cancel") } }, dismissButton = { TextButton(onClick = { cancelBooking = null }) { Text("Keep Booking") } }) }
}

@Composable
private fun TutorBookingCard(t: Tutor, onDetails: () -> Unit, onBook: () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha=.5f)), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TutorProfileHeader(t)
            if(t.specialty.isNotBlank()) { Text("SPECIALTIES", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(t.specialty, style = MaterialTheme.typography.bodyMedium) }
            if(t.bio.isNotBlank()) Text(t.bio, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
            Row(verticalAlignment = Alignment.CenterVertically) { Text("${t.hours} hrs/day", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.weight(1f)); Text("₦500/hr", color = MedicalTeal, fontWeight = FontWeight.Bold) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedButton(onClick = onDetails, modifier = Modifier.weight(1f)) { Text("View Profile") }; Button(onClick = onBook, enabled = t.status.uppercase() != "UNAVAILABLE", modifier = Modifier.weight(1f)) { Text("Book Tutor") } }
        }
    }
}
@Composable
private fun TutorProfileHeader(t: Tutor) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = MedicalTeal.copy(alpha=.12f), modifier = Modifier.size(58.dp)) {
            if(t.avatar != null) AsyncImage(model=t.avatar, contentDescription="Tutor avatar", modifier=Modifier.clip(CircleShape))
            else Box(contentAlignment=Alignment.Center) { Text(t.name.split(" ").take(2).mapNotNull { it.firstOrNull() }.joinToString("").uppercase().take(2), color=MedicalTeal, fontWeight=FontWeight.Bold) }
        }
        Column(Modifier.weight(1f).padding(start=12.dp), verticalArrangement=Arrangement.spacedBy(3.dp)) {
            Text(t.name, fontWeight=FontWeight.Bold, style=MaterialTheme.typography.titleMedium)
            Text(listOf(t.level,t.degree).filter{it.isNotBlank()}.joinToString(" • ").ifBlank { "Peer Tutor" }, style=MaterialTheme.typography.bodySmall, color=MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(color=(if(t.status.equals("AVAILABLE",true)) MedicalTeal else WarningAmber).copy(alpha=.12f), shape=RoundedCornerShape(8.dp)) { Text(t.status.replace('_',' ').lowercase().replaceFirstChar{it.uppercase()}, Modifier.padding(horizontal=8.dp,vertical=4.dp), style=MaterialTheme.typography.labelSmall, color=if(t.status.equals("AVAILABLE",true)) MedicalTeal else WarningAmber, fontWeight=FontWeight.SemiBold) }
        }
    }
}
@Composable
private fun BookingRequestDialog(t: Tutor, busy: Boolean, onDismiss: () -> Unit, onSubmit: (String,String,Int,String,String,String,String)->Unit) {
    var course by remember { mutableStateOf("") }; var topic by remember { mutableStateOf("") }; var hours by remember { mutableStateOf("2") }
    var date by remember { mutableStateOf(java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())) }
    var time by remember { mutableStateOf("4:00 PM - 6:00 PM") }; var location by remember { mutableStateOf("FAHS Library / Reading Room") }; var notes by remember { mutableStateOf("") }
    val parsedHours=hours.toIntOrNull()?.coerceIn(1,24) ?: 1
    val dateValid = runCatching { !java.time.LocalDate.parse(date).isBefore(java.time.LocalDate.now()) }.getOrDefault(false)
    AlertDialog(onDismissRequest=onDismiss, title={ Text("Request tutoring session") }, text={ Column(Modifier.heightIn(max=520.dp).verticalScroll(rememberScrollState()), verticalArrangement=Arrangement.spacedBy(9.dp)) {
        TutorProfileHeader(t); Text("₦500/hour • Estimated total ₦${parsedHours*TUTOR_RATE}", color=MedicalTeal, fontWeight=FontWeight.Bold)
        OutlinedTextField(course,{course=it},label={Text("Course code *")},singleLine=true)
        OutlinedTextField(topic,{topic=it},label={Text("Topic / focus *")},singleLine=true)
        OutlinedTextField(hours,{hours=it.filter(Char::isDigit).take(2)},label={Text("Duration in hours (1–24)")},singleLine=true)
        OutlinedTextField(date,{date=it},label={Text("Preferred date (YYYY-MM-DD)")},singleLine=true)
        OutlinedTextField(time,{time=it},label={Text("Preferred time range")},singleLine=true)
        OutlinedTextField(location,{location=it},label={Text("Location / online mode")},singleLine=true)
        OutlinedTextField(notes,{notes=it},label={Text("Notes (optional)")},minLines=2)
        Text("Your booking is recorded as awaiting payment. Tutor bank details are displayed privately in My Bookings.", style=MaterialTheme.typography.bodySmall)
    } }, confirmButton={ Button(onClick={ onSubmit(course,topic,parsedHours,date,time,location,notes) },enabled=!busy && course.isNotBlank() && topic.isNotBlank() && dateValid && time.isNotBlank() && location.isNotBlank() && (hours.toIntOrNull()?.let { it in 1..24 } == true)) { Text(if(busy) "Submitting…" else "Submit Booking") } }, dismissButton={ TextButton(onClick=onDismiss,enabled=!busy){Text("Cancel")} })
}
@Composable
private fun StudentBookingCard(b: JSONObject, bankBusy: Boolean, onBank: ()->Unit, onReceipt: ()->Unit, onCancel: ()->Unit) {
    val uriHandler = LocalUriHandler.current
    val status=b.optString("booking_status","AWAITING_PAYMENT"); val payment=b.optString("payment_status","UNPAID")
    val canCancel=status !in listOf("COMPLETED","CANCELLED"); val awaitingPayment=status=="AWAITING_PAYMENT"
    Card(shape=RoundedCornerShape(18.dp),border=androidx.compose.foundation.BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant.copy(alpha=.5f))) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment=Alignment.Top) { Column(Modifier.weight(1f)) { Text("${b.optString("course_code")} — ${b.optString("topic")}",fontWeight=FontWeight.Bold); Text("Tutor: ${b.optString("tutor_name")}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }; Text("₦${b.optInt("total_fee")}",fontWeight=FontWeight.ExtraBold,color=MedicalTeal) }
            Text("${b.optString("preferred_date")} • ${b.optString("preferred_time")}",style=MaterialTheme.typography.bodySmall)
            Text(b.optString("preferred_location"),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) { StatusPill(status); StatusPill(payment) }
            if(awaitingPayment) Button(onClick=onBank,enabled=!bankBusy,modifier=Modifier.fillMaxWidth()) { Icon(Icons.Default.AccountBalance,null); Text(if(bankBusy) "Loading transfer details…" else "View Bank Details") }
            if(awaitingPayment) OutlinedButton(onClick=onReceipt,modifier=Modifier.fillMaxWidth()) { Icon(Icons.Default.UploadFile,null); Text("Submit Payment Evidence") }
            if(status=="RECEIPT_SENT") Button(onClick=onReceipt,modifier=Modifier.fillMaxWidth()) { Text("Finalize Receipt Submission") }
            if(status=="AWAITING_TUTOR_CONFIRMATION") Text("Receipt submitted. Waiting for tutor confirmation.",style=MaterialTheme.typography.bodySmall,color=MedicalTeal)
            val signedReceipt = b.optString("receipt_signed_url").takeIf { it.startsWith("https://") }
            if(signedReceipt != null) OutlinedButton(onClick = { uriHandler.openUri(signedReceipt) }, modifier=Modifier.fillMaxWidth()) { Icon(Icons.Default.Description,null); Text("View submitted receipt") }
            if(status=="CONFIRMED") Text("Your session is confirmed. Coordinate details with your tutor.",style=MaterialTheme.typography.bodySmall,color=MedicalTeal)
            if(canCancel) TextButton(onClick=onCancel,modifier=Modifier.align(Alignment.End)) { Icon(Icons.Default.Cancel,null,modifier=Modifier.size(16.dp)); Text("Cancel booking") }
        }
    }
}
@Composable private fun StatusPill(label: String) { Surface(color=tutorStatusColor(label).copy(alpha=.12f),shape=RoundedCornerShape(8.dp)) { Text(label.replace('_',' ').lowercase().replaceFirstChar{it.uppercase()},Modifier.padding(horizontal=8.dp,vertical=4.dp),style=MaterialTheme.typography.labelSmall,color=tutorStatusColor(label),fontWeight=FontWeight.SemiBold) } }
@Composable private fun BankDetailRow(label:String,value:String) { Column { Text(label,style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant); Text(value,fontWeight=FontWeight.SemiBold) } }
@Composable private fun BookingSkeletonCard() { Card(shape=RoundedCornerShape(18.dp)) { Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { SkeletonBlock(Modifier.fillMaxWidth(.7f),18.dp); SkeletonBlock(Modifier.fillMaxWidth(.9f),12.dp); SkeletonBlock(Modifier.fillMaxWidth(.5f),12.dp); SkeletonBlock(Modifier.fillMaxWidth(),34.dp) } } }
@Composable private fun TutorBrandIcon(content: @Composable () -> Unit) { Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(AcademicNavy,MedicalTeal))),contentAlignment=Alignment.Center){content()} }
@Composable private fun TutorEmptyCard(filtered:Boolean=false) { Card(shape=RoundedCornerShape(18.dp)){Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.School,null,tint=MedicalTeal,modifier=Modifier.size(36.dp));Text(if(filtered) "No matching tutors" else "No tutors listed yet",fontWeight=FontWeight.SemiBold);if(filtered)Text("Try changing your search or availability filter.",color=MaterialTheme.colorScheme.onSurfaceVariant)}} }

@Composable private fun TutorSkeletonCard() { Card(shape=RoundedCornerShape(18.dp)) { Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement=Arrangement.spacedBy(9.dp)) { Row(verticalAlignment=Alignment.CenterVertically) { SkeletonBlock(Modifier.size(54.dp),54.dp); Column(Modifier.weight(1f).padding(start=10.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) { SkeletonBlock(Modifier.fillMaxWidth(.65f),16.dp); SkeletonBlock(Modifier.fillMaxWidth(.85f),12.dp) } }; SkeletonBlock(Modifier.fillMaxWidth(),12.dp); SkeletonBlock(Modifier.fillMaxWidth(.7f),12.dp); SkeletonBlock(Modifier.fillMaxWidth(),36.dp) } } }
