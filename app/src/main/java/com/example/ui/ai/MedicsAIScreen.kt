package com.example.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.Color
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
import android.graphics.BitmapFactory
import android.util.Base64
import java.util.concurrent.TimeUnit

private data class AIMessage(val role: String, val text: String, val imageData: String? = null, val imageMime: String? = null)
private enum class AIMode(val api: String, val label: String) { TUTOR("tutor", "Study tutor"), QUIZ("quiz", "Quiz maker"), SUMMARY("summarize", "Summarize notes") }

private val AIStarterPrompts = listOf(
    "Explain a difficult health-science topic simply.",
    "Create 5 MCQs with answers and explanations.",
    "Compare two concepts from my course.",
    "Summarize these lecture notes into a revision guide."
)

@Composable
fun MedicsAIScreen(client: SupabaseClient) {
    val context = LocalContext.current
    var messages by remember { mutableStateOf(emptyList<AIMessage>()) }
    var input by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(AIMode.TUTOR) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, busy) {
        val last = messages.size + if (busy) 1 else 0
        if (last > 0) listState.animateScrollToItem(last - 1)
    }

    suspend fun send(prompt: String, retryLast: Boolean = false) {
        val clean = prompt.trim()
        if (clean.isEmpty() || busy) return
        val base = if (retryLast && messages.lastOrNull()?.role == "user" && messages.last().text == clean) messages.dropLast(1) else messages
        val history = base + AIMessage("user", clean)
        messages = history
        input = ""; error = null; busy = true
        try {
            val reply = withContext(Dispatchers.IO) {
                val accessToken = client.getAuthToken() ?: throw IllegalStateException("Your session expired. Please sign in again.")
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
                        val msg = runCatching { JSONObject(body).optString("error") }.getOrNull().orEmpty()
                        throw IllegalStateException(msg.ifBlank { "AI request failed (HTTP ${response.code})." })
                    }
                    val result = JSONObject(body)
                    val answer = result.optString("reply").takeIf { it.isNotBlank() } ?: error("Empty AI response.")
                    val image = result.optJSONObject("generatedImage")
                    Pair(answer, image?.optString("data")?.takeIf { it.isNotBlank() })
                }
            }
            messages = messages + AIMessage("assistant", reply.first, reply.second, "image/png")
        } catch (e: Exception) { error = e.message ?: "Unable to connect." }
        finally { busy = false }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(42.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary) }
                    }
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text("Medics AI", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Medicine • Nursing • Radiography • Allied Health", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { messages = emptyList(); error = null; input = "" }, enabled = !busy) { Icon(Icons.Default.DeleteOutline, "Clear chat") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 10.dp)) {
                    AIMode.values().forEach { m -> FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) }) }
                }
            }
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (messages.isEmpty()) item {
                Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .38f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .12f), modifier = Modifier.size(52.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)) }
                        }
                        Text("What would you like to study?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Start with a prompt or ask your own question. Medics AI can help explain concepts, make practice quizzes and organize notes.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AIStarterPrompts.forEachIndexed { index, prompt ->
                            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { scope.launch { send(prompt) } }) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(listOf("✦", "✧", "↔", "▤")[index], color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (userMsg) Arrangement.End else Arrangement.Start) {
                    Surface(color = if (userMsg) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(17.dp), modifier = Modifier.widthIn(max = 340.dp)) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (userMsg) Text(msg.text, color = MaterialTheme.colorScheme.onPrimary) else AIFormattedText(msg.text)
                            if (!userMsg && !msg.imageData.isNullOrBlank()) {
                                val bitmap = remember(msg.imageData) {
                                    runCatching { BitmapFactory.decodeByteArray(Base64.decode(msg.imageData, Base64.DEFAULT), 0, Base64.decode(msg.imageData, Base64.DEFAULT).size)?.asImageBitmap() }.getOrNull()
                                }
                                if (bitmap != null) Image(bitmap, contentDescription = "Medics AI study illustration", modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(16.dp)))
                            }
                        }
                    }
                }
            }
            if (busy) item {
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f))) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("Medics AI is preparing your answer…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        com.example.ui.components.SkeletonBlock(Modifier.fillMaxWidth(.88f), 14.dp)
                        com.example.ui.components.SkeletonBlock(Modifier.fillMaxWidth(), 14.dp)
                        com.example.ui.components.SkeletonBlock(Modifier.fillMaxWidth(.72f), 14.dp)
                        com.example.ui.components.SkeletonBlock(Modifier.fillMaxWidth(.48f), 14.dp)
                    }
                }
            }
            if (error != null) item {
                Column {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = {
                        messages.lastOrNull { it.role == "user" }?.text?.let { p -> scope.launch { send(p, retryLast = true) } }
                    }) { Text("Retry") }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 3.dp) {
            Row(Modifier.fillMaxWidth().imePadding().padding(10.dp), verticalAlignment = Alignment.Bottom) {
                OutlinedTextField(input, { if (it.length <= 6000) input = it }, Modifier.weight(1f), placeholder = { Text(when (mode) { AIMode.SUMMARY -> "Paste your notes here…"; AIMode.QUIZ -> "Topic, level, and number of questions…"; else -> "Ask your study question…" }) }, maxLines = 4, shape = RoundedCornerShape(18.dp))
                IconButton(onClick = { scope.launch { send(input) } }, enabled = input.isNotBlank() && !busy) { Icon(Icons.Default.Send, "Send", tint = MaterialTheme.colorScheme.primary) }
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = if (bullet || numbered) Modifier.padding(start = 6.dp) else Modifier
                )
            }
        }
    }
}
