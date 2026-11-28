package com.example.ui.ai

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.supabase.SupabaseClient
import com.example.data.supabase.SupabaseConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private data class AIMessage(val role: String, val text: String, val imageData: String? = null, val imageMime: String? = null)
private enum class AIMode(val api: String, val label: String, val helper: String) {
    TUTOR("tutor", "Study tutor", "Clear explanations, examples and step-by-step teaching"),
    QUIZ("quiz", "Quiz maker", "Practice questions with answer keys and explanations"),
    SUMMARY("summarize", "Summarize notes", "Turn your pasted lecture notes into organized revision notes")
}

private val AIStarterPrompts = listOf(
    "Explain a difficult health-science topic simply.",
    "Create 5 MCQs with answers and explanations.",
    "Compare two concepts from my course.",
    "Summarize these lecture notes into a revision guide.",
    "Find published CBT questions from my course question bank."
)

@Composable
fun MedicsAIScreen(client: SupabaseClient) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var messages by remember { mutableStateOf(emptyList<AIMessage>()) }
    var input by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(AIMode.TUTOR) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var copiedIndex by remember { mutableIntStateOf(-1) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, busy) {
        val last = messages.size + if (busy) 1 else 0
        if (last > 0) runCatching { listState.animateScrollToItem(last - 1) }
    }

    suspend fun send(prompt: String, retryLast: Boolean = false) {
        val clean = prompt.trim()
        if (clean.isEmpty() || busy) return
        val base = if (retryLast && messages.lastOrNull()?.role == "user" && messages.last().text == clean) messages.dropLast(1) else messages
        val history = base + AIMessage("user", clean)
        messages = history
        input = ""; error = null; busy = true; copiedIndex = -1
        try {
            val reply = withContext(Dispatchers.IO) {
                val accessToken = client.getAuthToken() ?: throw IllegalStateException("Your sign-in session expired. Please sign in again.")
                val payload = JSONObject().put("mode", mode.api).put("messages", JSONArray().apply {
                    history.takeLast(12).forEach { put(JSONObject().put("role", it.role).put("content", it.text)) }
                })
                val req = Request.Builder().url("${SupabaseConfig.getUrl(context)}/functions/v1/medrad-ai")
                    .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                    .header("apikey", SupabaseConfig.getPublishableKey(context))
                    .header("Authorization", "Bearer $accessToken").build()
                client.okHttpClient.newBuilder().callTimeout(55, TimeUnit.SECONDS).build().newCall(req).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val message = runCatching { JSONObject(body).optString("error") }.getOrNull().orEmpty()
                        throw IllegalStateException(message.ifBlank { "Medics AI request failed (HTTP ${response.code})." })
                    }
                    val result = JSONObject(body)
                    val answer = result.optString("reply").takeIf { it.isNotBlank() } ?: throw IllegalStateException("Medics AI returned an empty response. Please retry.")
                    val image = result.optJSONObject("generatedImage")
                    Triple(answer, image?.optString("data")?.takeIf { it.isNotBlank() }, image?.optString("mimeType")?.takeIf { it.isNotBlank() } ?: "image/png")
                }
            }
            messages = messages + AIMessage("assistant", reply.first, reply.second, reply.third)
        } catch (e: Exception) {
            error = e.message ?: "Unable to connect to Medics AI. Check your connection and retry."
        } finally { busy = false }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Start a new conversation?") },
            text = { Text("This clears the messages from this screen. This chat isn't saved to your account.") },
            confirmButton = { TextButton(onClick = { messages = emptyList(); input = ""; error = null; showClearConfirm = false }) { Text("Clear chat") } },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Keep chat") } }
        )
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp)) }
                    }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text("Medics AI", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Your multidisciplinary study companion", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { showClearConfirm = true }, enabled = !busy && messages.isNotEmpty()) { Icon(Icons.Default.DeleteOutline, "Start new chat") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(top = 10.dp)) {
                    AIMode.values().forEach { m ->
                        FilterChip(selected = mode == m, onClick = { mode = m }, enabled = !busy, label = { Text(m.label) })
                    }
                }
                Text(mode.helper, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp, top = 3.dp))
            }
        }

        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (messages.isEmpty()) item {
                Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .38f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .12f), modifier = Modifier.size(54.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)) }
                        }
                        Text("What would you like to study?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Ask a question or tap a starter. Use the modes above to teach, create practice quizzes, or organize notes.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AIStarterPrompts.forEachIndexed { index, prompt ->
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { scope.launch { send(prompt) } }) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(listOf("✦", "✧", "↔", "▤", "⌕")[index], color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                                    Text(prompt, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    Icon(Icons.Default.Send, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
            items(messages) { msg ->
                val userMsg = msg.role == "user"
                Column(Modifier.fillMaxWidth(), horizontalAlignment = if (userMsg) Alignment.End else Alignment.Start) {
                    Surface(
                        color = if (userMsg) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(if (userMsg) 20.dp else 20.dp),
                        modifier = Modifier.widthIn(max = if (userMsg) 340.dp else 600.dp)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            if (userMsg) Text(msg.text, color = MaterialTheme.colorScheme.onPrimary)
                            else AIFormattedText(msg.text)
                            if (!userMsg && !msg.imageData.isNullOrBlank()) {
                                val bitmap = remember(msg.imageData, msg.imageMime) {
                                    runCatching {
                                        val bytes = Base64.decode(msg.imageData, Base64.DEFAULT)
                                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                    }.getOrNull()
                                }
                                if (bitmap != null) Image(bitmap, contentDescription = "Medics AI educational illustration", modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).clip(RoundedCornerShape(16.dp)))
                                else Text("The study illustration couldn't be displayed.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (!userMsg) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { clipboard.setText(AnnotatedString(msg.text)); copiedIndex = messages.indexOf(msg) }) {
                                Icon(Icons.Default.ContentCopy, null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (copiedIndex == messages.indexOf(msg)) "Copied" else "Copy answer", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            if (busy) item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f))) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("Medics AI is working on your response…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        com.example.ui.components.SkeletonBlock(Modifier.fillMaxWidth(.88f), 14.dp)
                        com.example.ui.components.SkeletonBlock(Modifier.fillMaxWidth(), 14.dp)
                        com.example.ui.components.SkeletonBlock(Modifier.fillMaxWidth(.72f), 14.dp)
                        com.example.ui.components.SkeletonBlock(Modifier.fillMaxWidth(.48f), 14.dp)
                    }
                }
            }
            if (error != null) item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(error.orEmpty(), color = MaterialTheme.colorScheme.onErrorContainer)
                        TextButton(onClick = {
                            messages.lastOrNull { it.role == "user" }?.text?.let { p -> scope.launch { send(p, retryLast = true) } }
                        }, enabled = !busy) { Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(4.dp)); Text("Retry") }
                    }
                }
            }
        }

        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 4.dp) {
            Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 10.dp, vertical = 9.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { if (it.length <= 6000) input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(when (mode) { AIMode.SUMMARY -> "Paste lecture notes here…"; AIMode.QUIZ -> "Topic, level, and number of questions…"; else -> "Ask your study question…" }) },
                        maxLines = 5,
                        shape = RoundedCornerShape(20.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    FilledIconButton(onClick = { scope.launch { send(input) } }, enabled = input.isNotBlank() && !busy, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Send, "Send message") }
                }
                Text("Educational support only • verify important information with course materials and qualified instructors", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), maxLines = 2)
            }
        }
    }
}

@Composable
private fun AIFormattedText(raw: String) {
    val lines = raw.replace("\r\n", "\n").split("\n")
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        lines.forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isBlank()) Spacer(Modifier.height(3.dp))
            else {
                val heading = trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ")
                val bullet = trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ")
                val numbered = Regex("^\\d+[.)]\\s+").containsMatchIn(trimmed)
                val clean = when {
                    trimmed.startsWith("### ") -> trimmed.drop(4)
                    trimmed.startsWith("## ") -> trimmed.drop(3)
                    trimmed.startsWith("# ") -> trimmed.drop(2)
                    bullet -> trimmed.drop(2)
                    numbered -> trimmed.replaceFirst(Regex("^\\d+[.)]\\s+"), "")
                    else -> trimmed
                }
                Text(buildAnnotatedString {
                    val boldRegex = Regex("\\*\\*(.+?)\\*\\*")
                    var cursor = 0
                    boldRegex.findAll(clean).forEach { match ->
                        append(clean.substring(cursor, match.range.first))
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(match.groupValues[1]) }
                        cursor = match.range.last + 1
                    }
                    append(clean.substring(cursor))
                }, style = if (heading) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = if (bullet || numbered) Modifier.padding(start = 6.dp) else Modifier
                )
            }
        }
    }
}
