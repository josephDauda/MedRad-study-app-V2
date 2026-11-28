package com.example.ui.tutors

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.supabase.SupabaseClient
import com.example.ui.theme.MedicalTeal
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun TutorWorkspaceScreen(client: SupabaseClient) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    var profile by remember { mutableStateOf<JSONObject?>(null) }
    var bank by remember { mutableStateOf<JSONObject?>(null) }
    var bookings by remember { mutableStateOf(emptyList<JSONObject>()) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("") }
    var degree by remember { mutableStateOf("") }
    var specialties by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("2") }
    var availability by remember { mutableStateOf("AVAILABLE") }
    var bankName by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("") }
    var accountNumber by remember { mutableStateOf("") }
    var cancelTarget by remember { mutableStateOf<JSONObject?>(null) }
    var cancelReason by remember { mutableStateOf("") }

    suspend fun call(action: String, payload: JSONObject = JSONObject()): JSONObject {
        val raw = client.tutorApiRequest(action, payload).getOrElse { throw it }.let { JSONObject(it) }
        if (!raw.optBoolean("ok")) throw IllegalStateException(raw.optString("error", "Tutor workspace request failed"))
        return raw
    }
    suspend fun refresh() {
        loading = true
        try {
            val d = call("tutor_get_my_profile").optJSONObject("data") ?: JSONObject()
            profile = d.optJSONObject("tutorProfile"); bank = d.optJSONObject("bankAccount")
            profile?.let { p ->
                name=p.optString("display_name"); level=p.optString("academic_level"); degree=p.optString("class_of_degree")
                specialties=p.optString("specializations"); bio=p.optString("bio"); hours=p.optInt("daily_available_hours",2).toString()
                availability=p.optString("availability_status","AVAILABLE")
            }
            if (profile != null) {
                val arr=call("tutor_list_bookings").optJSONArray("data") ?: JSONArray()
                bookings=(0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
                bank?.let { b -> bankName=b.optString("bank_name"); accountName=b.optString("account_name"); accountNumber=b.optString("account_number") }
            }
        } catch(e:Exception) { notice=e.message ?: "Unable to load Tutor Workspace." }
        finally { loading=false }
    }
    suspend fun saveProfile() {
        busy=true
        try {
            profile=call("tutor_update_profile", JSONObject().put("displayName",name).put("academicLevel",level).put("classOfDegree",degree).put("specializations",specialties).put("bio",bio).put("dailyAvailableHours",hours.toIntOrNull() ?: 2).put("availabilityStatus",availability)).optJSONObject("data")
            notice="Tutor profile saved."
        } catch(e:Exception) { notice=e.message ?: "Profile save failed." }
        finally { busy=false }
    }
    suspend fun saveBank() {
        busy=true
        try {
            bank=call("tutor_upsert_bank_account", JSONObject().put("bankName",bankName).put("accountName",accountName).put("accountNumber",accountNumber.trim())).optJSONObject("data")
            notice="Private bank details saved."
        } catch(e:Exception) { notice=e.message ?: "Bank details save failed." }
        finally { busy=false }
    }
    suspend fun bookingAction(action:String, b:JSONObject, reason:String="") {
        busy=true
        try {
            val payload=JSONObject().put("bookingId",b.optString("id"))
            if(action=="tutor_cancel_booking") payload.put("cancellationReason",reason)
            call(action,payload)
            notice=when(action) { "tutor_confirm_booking" -> "Payment acknowledged. Booking confirmed."; "tutor_complete_booking" -> "Session marked completed."; else -> "Booking cancelled." }
            cancelTarget=null
            refresh()
        } catch(e:Exception) { notice=e.message ?: "Booking action failed." }
        finally { busy=false }
    }

    LaunchedEffect(Unit) { refresh() }
    Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text("Tutor Workspace",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold); Text("Profile, private payout details, and your tutoring sessions.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
            IconButton(onClick={scope.launch{refresh()}},enabled=!loading) { Icon(Icons.Default.Refresh,"Refresh",tint=MedicalTeal) }
        }
        if(loading) {
            repeat(3) { Card { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { com.example.ui.components.SkeletonBlock(Modifier.fillMaxWidth(.65f),18.dp); com.example.ui.components.SkeletonBlock(Modifier.fillMaxWidth(),12.dp); com.example.ui.components.SkeletonBlock(Modifier.fillMaxWidth(.8f),12.dp) } } }
        } else if(profile==null) {
            Card(shape=RoundedCornerShape(18.dp)) { Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text("Tutor access not assigned",fontWeight=FontWeight.Bold); Text("Tutor Workspace is available to students formally assigned as tutors. If you have been appointed, contact your administrator to activate your tutor profile.",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant); Button(onClick={scope.launch{refresh()}},modifier=Modifier.align(Alignment.End)) { Text("Retry") } } }
        } else {
            Card(shape=RoundedCornerShape(18.dp)) { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                Text("Tutor Profile",fontWeight=FontWeight.Bold)
                OutlinedTextField(name,{name=it},label={Text("Display name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(level,{level=it},label={Text("Academic level")},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(degree,{degree=it},label={Text("Degree / class")},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(specialties,{specialties=it},label={Text("Specializations")},minLines=2,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(bio,{bio=it},label={Text("Tutor bio")},minLines=3,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(hours,{hours=it.filter(Char::isDigit).take(2)},label={Text("Available hours daily (1–24)")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically) { Text("Availability"); listOf("AVAILABLE","BUSY","UNAVAILABLE").forEach { s -> FilterChip(selected=availability==s,onClick={availability=s},label={Text(s.lowercase().replaceFirstChar{it.uppercase()})}) } }
                Button(onClick={scope.launch{saveProfile()}},enabled=!busy && name.isNotBlank() && degree.isNotBlank() && specialties.isNotBlank() && bio.isNotBlank() && (hours.toIntOrNull()?.let { it in 1..24 } == true),modifier=Modifier.fillMaxWidth()) { Icon(Icons.Default.Save,null); Text(if(busy) "Saving…" else "Save Tutor Profile") }
                Text("Listing status: ${profile?.optString("listing_status")?.replace('_',' ') ?: "—"} • Admin activation may be required.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            } }
            Card(shape=RoundedCornerShape(18.dp)) { Column(Modifier.fillMaxWidth().padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                Text("Private Bank Details",fontWeight=FontWeight.Bold)
                Text("These details are shown to students only for their active booking payment flow.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(bankName,{bankName=it},label={Text("Bank name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(accountName,{accountName=it},label={Text("Account name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedTextField(accountNumber,{accountNumber=it.filter(Char::isDigit).take(10)},label={Text("10-digit account number")},singleLine=true,modifier=Modifier.fillMaxWidth())
                Button(onClick={scope.launch{saveBank()}},enabled=!busy && bankName.isNotBlank() && accountName.isNotBlank() && accountNumber.length==10,modifier=Modifier.fillMaxWidth()) { Icon(Icons.Default.AccountBalance,null); Text("Save Bank Details") }
            } }
            Text("My Tutoring Sessions",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            if(bookings.isEmpty()) Card { Text("No tutoring sessions yet.",Modifier.padding(16.dp),color=MaterialTheme.colorScheme.onSurfaceVariant) }
            bookings.forEach { b ->
                Card(shape=RoundedCornerShape(16.dp)) { Column(Modifier.fillMaxWidth().padding(13.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment=Alignment.Top) { Column(Modifier.weight(1f)) { Text("${b.optString("course_code")} — ${b.optString("topic")}",fontWeight=FontWeight.Bold); Text("Student: ${b.optString("student_name")}",style=MaterialTheme.typography.bodySmall) }; Text("₦${b.optInt("total_fee")}",color=MedicalTeal,fontWeight=FontWeight.Bold) }
                    Text("${b.optString("preferred_date")} • ${b.optString("preferred_time")} • ${b.optString("preferred_location")}",style=MaterialTheme.typography.bodySmall)
                    Text("Status: ${b.optString("booking_status").replace('_',' ')} • Payment: ${b.optString("payment_status").replace('_',' ')}",style=MaterialTheme.typography.labelMedium)
                    b.optString("notes").takeIf{it.isNotBlank()}?.let{Text("Student note: $it",style=MaterialTheme.typography.bodySmall)}
                    b.optString("receipt_signed_url").takeIf{it.startsWith("https://")}?.let{url->OutlinedButton(onClick={uriHandler.openUri(url)},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Description,null);Text("View Payment Receipt")} }
                    if(b.optString("booking_status")=="AWAITING_TUTOR_CONFIRMATION") Button(onClick={scope.launch{bookingAction("tutor_confirm_booking",b)}},enabled=!busy,modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.CheckCircle,null);Text("Acknowledge Payment & Confirm")}
                    if(b.optString("booking_status")=="CONFIRMED") Button(onClick={scope.launch{bookingAction("tutor_complete_booking",b)}},enabled=!busy,modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.CheckCircle,null);Text("Mark Session Completed")}
                    if(b.optString("booking_status") !in listOf("COMPLETED","CANCELLED")) OutlinedButton(onClick={cancelTarget=b},enabled=!busy,modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Cancel,null);Text("Cancel Session")}
                } }
            }
        }
    }
    notice?.let{AlertDialog(onDismissRequest={notice=null},title={Text("Tutor Workspace")},text={Text(it)},confirmButton={TextButton(onClick={notice=null}){Text("OK")}})}
    cancelTarget?.let{b->AlertDialog(onDismissRequest={if(!busy)cancelTarget=null},title={Text("Cancel tutoring session?")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){Text("${b.optString("course_code")} — ${b.optString("topic")}");OutlinedTextField(cancelReason,{cancelReason=it},label={Text("Reason (optional)")},minLines=2)}},confirmButton={Button(onClick={scope.launch{bookingAction("tutor_cancel_booking",b,cancelReason)}},enabled=!busy){Text("Confirm Cancel")}},dismissButton={TextButton(onClick={cancelTarget=null}){Text("Keep Session")}})}
}
