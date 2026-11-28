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
fun FeedCategoryAdminDialog(client: SupabaseClient, bridgeToken: String?, onDismiss: () -> Unit) {
    var categories by remember { mutableStateOf(listOf<JSONObject>()) }
    var loading by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var slug by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var discipline by remember { mutableStateOf("General") }
    var whatsapp by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf("100") }
    var active by remember { mutableStateOf(true) }
    var editing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    suspend fun load() {
        loading = true; error = null
        try {
            val res = client.medicalFeedsRequest("admin_list_feed_categories", JSONObject(), bridgeToken)
            val json = JSONObject(res.getOrElse { throw it })
            if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "Unable to load categories"))
            val arr = json.optJSONArray("data") ?: JSONArray()
            categories = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        } catch (e: Exception) { error = e.message ?: "Category management unavailable" }
        finally { loading = false }
    }
    fun select(category: JSONObject) {
        slug = category.optString("slug"); name = category.optString("name"); description = category.optString("description")
        discipline = category.optString("disciplineGroup", category.optString("discipline_group", "General"))
        whatsapp = category.optString("whatsappUrl", category.optString("whatsapp_url"))
        sortOrder = category.optInt("sortOrder", category.optInt("sort_order", 100)).toString()
        active = category.optBoolean("isActive", category.optBoolean("is_active", true))
        editing = true
    }
    LaunchedEffect(Unit) { load() }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Feed Categories") },
        text = { Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (loading) repeat(3) { FeedCommentSkeleton() }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text("Existing categories", style = MaterialTheme.typography.titleSmall)
            categories.forEach { cat ->
                Card(onClick = { select(cat) }) { Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(cat.optString("name"), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold); Text(cat.optString("slug") + " • " + cat.optString("disciplineGroup", cat.optString("discipline_group")), style = MaterialTheme.typography.labelSmall) }
                    Text(if (cat.optBoolean("isActive", cat.optBoolean("is_active", true))) "Active" else "Inactive", color = MedicalTeal, style = MaterialTheme.typography.labelSmall)
                } }
            }
            TextButton(onClick = { slug = ""; name = ""; description = ""; discipline = "General"; whatsapp = ""; sortOrder = "100"; active = true; editing = true }) { Text("＋ Add category") }
            if (editing) {
                HorizontalDivider()
                Text(if (slug.isBlank()) "Create category" else "Edit category", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(slug, { slug = it.lowercase().replace(Regex("[^a-z0-9_-]"), "") }, label = { Text("Slug") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedTextField(discipline, { discipline = it }, label = { Text("Discipline group") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(whatsapp, { whatsapp = it }, label = { Text("WhatsApp community HTTPS link (optional)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(sortOrder, { sortOrder = it.filter { ch -> ch.isDigit() } }, label = { Text("Sort order") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) { Checkbox(active, { active = it }); Text("Category active") }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { editing = false }) { Text("Cancel") }
                    Button(enabled = !saving && slug.isNotBlank() && name.isNotBlank(), onClick = {
                        saving = true
                        scope.launch {
                            try {
                                val payload = JSONObject().put("slug", slug.trim()).put("name", name.trim()).put("description", description.trim()).put("disciplineGroup", discipline.trim()).put("whatsappUrl", whatsapp.trim().takeIf { it.startsWith("https://") }).put("sortOrder", sortOrder.toIntOrNull() ?: 100).put("isActive", active)
                                val res = client.medicalFeedsRequest("admin_upsert_feed_category", payload, bridgeToken)
                                val json = JSONObject(res.getOrElse { throw it })
                                if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "Category save failed"))
                                editing = false; load()
                            } catch (e: Exception) { error = e.message ?: "Category save failed" }
                            finally { saving = false }
                        }
                    }) { Text(if (saving) "Saving…" else "Save category") }
                }
            }
        } },
        confirmButton = { TextButton(onClick = { scope.launch { load() } }, enabled = !loading) { Text("Refresh") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
