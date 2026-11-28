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
import com.example.ui.theme.MedicalTeal

@Composable
fun FeedActivityDialog(client: SupabaseClient, bridgeToken: String?, onDismiss: () -> Unit, onOpenPost: (String) -> Unit, onUnreadCount: (Int) -> Unit) {
    var items by remember { mutableStateOf(listOf<JSONObject>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var markingAllRead by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun load() {
        loading = true; error = null
        try {
            val res = client.medicalFeedsRequest("list_feed_notifications", JSONObject(), bridgeToken)
            val json = JSONObject(res.getOrElse { throw it })
            if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "Unable to load activity"))
            val arr = json.optJSONArray("data") ?: JSONArray()
            items = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            onUnreadCount(items.count { !it.optBoolean("isRead", it.optBoolean("is_read")) })
        } catch (e: Exception) { error = e.message ?: "Unable to load activity" }
        finally { loading = false }
    }
    LaunchedEffect(Unit) { load() }

    val unreadItems = items.filter { !it.optBoolean("isRead", it.optBoolean("is_read")) }
    suspend fun markAllRead() {
        if (markingAllRead || unreadItems.isEmpty()) return
        markingAllRead = true
        var failed = 0
        val updatedIds = mutableSetOf<String>()
        unreadItems.forEach { item ->
            val success = runCatching {
                val res = client.medicalFeedsRequest("mark_feed_notification_read", JSONObject().put("notificationId", item.optString("id")), bridgeToken)
                JSONObject(res.getOrElse { throw it }).optBoolean("ok")
            }.getOrDefault(false)
            if (success) updatedIds += item.optString("id") else failed++
        }
        items = items.map { item ->
            if (item.optString("id") in updatedIds) JSONObject(item.toString()).put("isRead", true) else item
        }
        onUnreadCount(items.count { !it.optBoolean("isRead", it.optBoolean("is_read")) })
        error = if (failed > 0) "$failed notification(s) could not be marked read. Tap Refresh and retry." else null
        markingAllRead = false
    }
    AlertDialog(onDismissRequest = onDismiss, title = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Community Activity")
            TextButton(onClick = { scope.launch { markAllRead() } }, enabled = !loading && !markingAllRead && unreadItems.isNotEmpty()) { Text(if (markingAllRead) "Updating…" else "Mark all read") }
        }
    },
        text = { Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (loading) repeat(4) { FeedCommentSkeleton() }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (error != null && items.isEmpty()) TextButton(onClick = { scope.launch { load() } }, enabled = !loading) { Text("Try again") }
            if (!loading && items.isEmpty() && error == null) Text("You're all caught up. No feed activity yet.")
            items.forEach { n ->
                Card(onClick = {
                    scope.launch {
                        val markResult = runCatching {
                            val res = client.medicalFeedsRequest("mark_feed_notification_read", JSONObject().put("notificationId", n.optString("id")), bridgeToken)
                            val json = JSONObject(res.getOrElse { throw it })
                            json.optBoolean("ok")
                        }.getOrDefault(false)
                        if (!markResult && !n.optBoolean("isRead", n.optBoolean("is_read"))) {
                            error = "Couldn't update read status. Please refresh and try again."
                            return@launch
                        }
                        if (markResult) {
                            items = items.map { item ->
                                if (item.optString("id") == n.optString("id")) JSONObject(item.toString()).put("isRead", true) else item
                            }
                            onUnreadCount(items.count { !it.optBoolean("isRead", it.optBoolean("is_read")) })
                        }
                        val postId = n.optString("postId", n.optString("post_id"))
                        if (postId.isNotBlank()) { onOpenPost(postId); onDismiss() }
                        else load()
                    }
                }) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(n.optString("message", "Community activity"), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        Text(n.optString("createdAt", n.optString("created_at")).take(16).replace("T", " "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!n.optBoolean("isRead", n.optBoolean("is_read"))) Text("Unread • Tap to open", color = MedicalTeal, style = MaterialTheme.typography.labelSmall)
        else Text("Read", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } },
        confirmButton = { TextButton(onClick = { scope.launch { load() } }, enabled = !loading && !markingAllRead) { Text("Refresh") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
