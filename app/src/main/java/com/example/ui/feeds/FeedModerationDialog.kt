package com.example.ui.feeds

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import com.example.data.supabase.SupabaseClient

@Composable
fun FeedModerationDialog(client: SupabaseClient, bridgeToken: String?, onDismiss: () -> Unit) {
    var reports by remember { mutableStateOf(listOf<JSONObject>()) }
    var status by remember { mutableStateOf("OPEN") }
    var loading by remember { mutableStateOf(false) }
    var busyId by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    suspend fun load() {
        loading = true; error = null
        try {
            val res = client.medicalFeedsRequest("admin_list_feed_reports", JSONObject().put("status", status), bridgeToken)
            val json = JSONObject(res.getOrElse { throw it })
            if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "Could not load moderation reports"))
            val arr = json.optJSONArray("data") ?: JSONArray()
            reports = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        } catch (e: Exception) { error = e.message ?: "Moderation queue unavailable" }
        finally { loading = false }
    }
    LaunchedEffect(status) { load() }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Feed Moderation") },
        text = { Column(Modifier.fillMaxWidth().heightIn(max = 550.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("OPEN", "REVIEWED", "RESOLVED", "DISMISSED", "ALL").forEach { s -> FilterChip(status == s, { status = s }, label = { Text(s.lowercase().replaceFirstChar { it.uppercase() }) }) } }
            if (loading) repeat(3) { FeedCommentSkeleton() }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (!loading && reports.isEmpty() && error == null) Text("No reports in this queue.")
            reports.forEach { r ->
                Card { Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("${r.optString("targetType", r.optString("target_type"))} • ${r.optString("reason")}", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text("Reported content: " + r.optString("targetPreview", r.optString("target_preview")).take(260), style = MaterialTheme.typography.bodySmall)
                    Text("Author: " + r.optString("targetAuthorName", r.optString("target_author_name", "Unknown")) + " • Reported by " + r.optString("reporterEmail", r.optString("reporter_email")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    r.optString("details").takeIf { it.isNotBlank() }?.let { Text("Details: $it", style = MaterialTheme.typography.bodySmall) }
                    Text("Status: " + r.optString("status", "OPEN"), style = MaterialTheme.typography.labelSmall)
                    if (busyId == r.optString("id")) LinearProgressIndicator(Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        listOf("MARK_REVIEWED", "DISMISS", "REMOVE_CONTENT", if (r.optBoolean("targetAuthorSuspended", r.optBoolean("target_author_suspended"))) "UNSUSPEND_AUTHOR" else "SUSPEND_AUTHOR").forEach { action ->
                            TextButton(enabled = busyId.isBlank(), onClick = {
                                busyId = r.optString("id")
                                scope.launch {
                                    try {
                                        val res = client.medicalFeedsRequest("admin_resolve_feed_report", JSONObject().put("reportId", r.optString("id")).put("moderationAction", action).put("resolutionNote", ""), bridgeToken)
                                        val json = JSONObject(res.getOrElse { throw it })
                                        if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "Action failed"))
                                        load()
                                    } catch (e: Exception) { error = e.message ?: "Moderation action failed" }
                                    finally { busyId = "" }
                                }
                            }) { Text(action.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                } }
            }
        } },
        confirmButton = { TextButton(onClick = { scope.launch { load() } }, enabled = !loading) { Text("Refresh") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
