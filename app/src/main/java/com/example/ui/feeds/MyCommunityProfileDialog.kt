package com.example.ui.feeds

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject
import com.example.data.supabase.SupabaseClient

@Composable
fun MyCommunityProfileDialog(client: SupabaseClient, initialBridgeToken: String?, onDismiss: () -> Unit, onBridge: (String, Long) -> Unit, onSaved: () -> Unit) {
    var bridge by remember { mutableStateOf(initialBridgeToken) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var verifying by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var displayName by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("") }
    var specialty by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var interests by remember { mutableStateOf("") }
    var profileLoaded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun loadProfile(token: String) {
        loading = true
        try {
            val res = client.medicalFeedsRequest("get_my_community_profile", JSONObject(), token)
            val json = JSONObject(res.getOrElse { throw it })
            if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "Unable to load your profile"))
            val profile = json.optJSONObject("data")?.optJSONObject("profile") ?: JSONObject()
            displayName = profile.optString("displayName", profile.optString("display_name"))
            department = profile.optString("department")
            level = profile.optString("academicLevel", profile.optString("academic_level"))
            specialty = profile.optString("specialization")
            bio = profile.optString("bio")
            interests = profile.optString("academicInterests", profile.optString("academic_interests"))
            profileLoaded = true
        } catch (e: Exception) { error = e.message ?: "Unable to load profile" }
        finally { loading = false }
    }
    LaunchedEffect(bridge) { if (!bridge.isNullOrBlank() && !profileLoaded) loadProfile(bridge!!) }

    AlertDialog(onDismissRequest = onDismiss, title = { Text("My Community Profile") },
        text = { Column(Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Complete your scholar identity. Personal contact details are intentionally not included in this editor.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (bridge.isNullOrBlank()) {
                OutlinedTextField(email, { email = it }, label = { Text("Medics account email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(password, { password = it }, label = { Text("Account password") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(enabled = !verifying && email.contains("@") && password.isNotBlank(), onClick = {
                    verifying = true; error = null
                    scope.launch {
                        try {
                            val res = client.medicalFeedsRequest("feed_verify_session", JSONObject().put("email", email.trim().lowercase()).put("password", password))
                            val json = JSONObject(res.getOrElse { throw it })
                            if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "Account verification failed"))
                            val data = json.optJSONObject("data") ?: JSONObject()
                            bridge = data.optString("token")
                            val expiry = data.optLong("expiresAt", System.currentTimeMillis() + 600000)
                            password = ""; onBridge(bridge.orEmpty(), expiry)
                        } catch (e: Exception) { error = e.message ?: "Verification failed" }
                        finally { verifying = false }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(if (verifying) "Verifying…" else "Verify account to edit") }
            } else if (loading) repeat(4) { FeedCommentSkeleton() }
            else if (profileLoaded) {
                OutlinedTextField(displayName, { displayName = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(department, { department = it }, label = { Text("Department / track") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(level, { level = it }, label = { Text("Academic level") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(specialty, { specialty = it }, label = { Text("Specialization") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(bio, { bio = it }, label = { Text("Bio") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                OutlinedTextField(interests, { interests = it }, label = { Text("Academic interests") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Button(enabled = !saving && displayName.trim().length >= 2 && department.isNotBlank(), onClick = {
                    saving = true; error = null
                    scope.launch {
                        try {
                            val payload = JSONObject().put("displayName", displayName.trim()).put("department", department.trim()).put("academicLevel", level.trim()).put("specialization", specialty.trim()).put("bio", bio.trim()).put("academicInterests", interests.trim()).put("showWhatsapp", false)
                            val res = client.medicalFeedsRequest("upsert_community_profile", payload, bridge)
                            val json = JSONObject(res.getOrElse { throw it })
                            if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "Could not save profile"))
                            onSaved()
                            onDismiss()
                        } catch (e: Exception) { error = e.message ?: "Save failed" }
                        finally { saving = false }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(if (saving) "Saving…" else "Save profile") }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
