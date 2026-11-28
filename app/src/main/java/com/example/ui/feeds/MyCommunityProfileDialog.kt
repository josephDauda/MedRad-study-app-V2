package com.example.ui.feeds

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import android.net.Uri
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
    var avatarUrl by remember { mutableStateOf<String?>(null) }
    var coverUrl by remember { mutableStateOf<String?>(null) }
    var uploadingImage by remember { mutableStateOf(false) }
    var profileLoaded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    suspend fun uploadProfileImage(uri: Uri, mediaKind: String) {
        uploadingImage = true; error = null
        try {
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            if (!mime.startsWith("image/")) throw IllegalArgumentException("Choose an image file.")
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("Could not read selected image.")
            if (bytes.isEmpty() || bytes.size > 5 * 1024 * 1024) throw IllegalArgumentException("Image must be 5 MB or smaller.")
            val signatureRes = client.medicalFeedsRequest("get_feed_cloudinary_signature", JSONObject().put("mediaKind", mediaKind), bridge)
            val signatureJson = JSONObject(signatureRes.getOrElse { throw it })
            if (!signatureJson.optBoolean("ok")) throw IllegalStateException(signatureJson.optString("error", "Upload signature unavailable"))
            val signature = signatureJson.optJSONObject("data") ?: throw IllegalStateException("Upload signature missing")
            val uploadRes = client.uploadFeedMediaSigned(signature, bytes, uri.lastPathSegment?.substringAfterLast('/') ?: "$mediaKind.jpg", mime)
            val uploaded = JSONObject(uploadRes.getOrElse { throw it })
            val secureUrl = uploaded.optString("secure_url")
            if (!secureUrl.startsWith("https://")) throw IllegalStateException("Upload returned an invalid image URL")
            if (mediaKind == "avatar") avatarUrl = secureUrl else coverUrl = secureUrl
        } catch (e: Exception) { error = e.message ?: "Image upload failed" }
        finally { uploadingImage = false }
    }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) scope.launch { uploadProfileImage(uri, "avatar") } }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) scope.launch { uploadProfileImage(uri, "cover") } }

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
            avatarUrl = profile.optString("avatarUrl", profile.optString("avatar_url")).takeIf { it.startsWith("https://") }
            coverUrl = profile.optString("coverImageUrl", profile.optString("cover_image_url")).takeIf { it.startsWith("https://") }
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
                coverUrl?.let { AsyncImage(model = it, contentDescription = "Community cover preview", modifier = Modifier.fillMaxWidth().height(100.dp)) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !uploadingImage, modifier = Modifier.weight(1f)) { Text(if (uploadingImage) "Uploading…" else "Profile photo") }
                    OutlinedButton(onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !uploadingImage, modifier = Modifier.weight(1f)) { Text("Cover banner") }
                }
                avatarUrl?.let { AsyncImage(model = it, contentDescription = "Community avatar preview", modifier = Modifier.size(72.dp)) }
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
                            val payload = JSONObject().put("displayName", displayName.trim()).put("department", department.trim()).put("academicLevel", level.trim()).put("specialization", specialty.trim()).put("bio", bio.trim()).put("academicInterests", interests.trim()).put("avatarUrl", avatarUrl).put("coverImageUrl", coverUrl).put("showWhatsapp", false)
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
