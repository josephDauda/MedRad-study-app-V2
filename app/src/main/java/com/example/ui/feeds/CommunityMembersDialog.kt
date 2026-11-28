package com.example.ui.feeds

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.json.JSONArray
import com.example.data.supabase.SupabaseClient

@Composable
fun CommunityMembersDialog(client: SupabaseClient, bridgeToken: String?, initialProfileId: String? = null, onDismiss: () -> Unit, onFollow: suspend (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var members by remember { mutableStateOf(listOf<JSONObject>()) }
    var directoryHasMore by remember { mutableStateOf(false) }
    var directoryNextOffset by remember { mutableIntStateOf(0) }
    var departmentFilter by remember { mutableStateOf("All departments") }
    var levelFilter by remember { mutableStateOf("All levels") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf<JSONObject?>(null) }
    var profile by remember { mutableStateOf<JSONObject?>(null) }
    var profileLoading by remember { mutableStateOf(false) }
    var memberPosts by remember { mutableStateOf(listOf<JSONObject>()) }
    var postsLoading by remember { mutableStateOf(false) }
    var connections by remember { mutableStateOf(listOf<JSONObject>()) }
    var connectionsLoading by remember { mutableStateOf(false) }
    var connectionType by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    suspend fun loadMembers(search: String, offset: Int = 0, append: Boolean = false) {
        loading = true; error = null
        try {
            val result = client.medicalFeedsRequest("list_community_members", JSONObject().put("searchQuery", search.trim()).put("department", "ALL").put("academicLevel", "ALL").put("sortBy", "suggested").put("limit", 40).put("offset", offset), bridgeToken)
            val json = JSONObject(result.getOrElse { throw it })
            if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "Unable to load scholars"))
            val data = json.optJSONObject("data") ?: JSONObject()
            val arr = data.optJSONArray("members") ?: JSONArray()
            val newMembers = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            members = if (append) (members + newMembers).distinctBy { it.optString("id") } else newMembers
            directoryHasMore = data.optBoolean("hasMore", false)
            directoryNextOffset = data.optInt("nextOffset", offset + newMembers.size)
        } catch (e: Exception) { error = e.message ?: "Unable to load community members" }
        finally { loading = false }
    }
    suspend fun loadProfile(id: String) {
        profileLoading = true; profile = null
        try {
            val result = client.medicalFeedsRequest("get_community_member_profile", JSONObject().put("profileId", id), bridgeToken)
            val json = JSONObject(result.getOrElse { throw it })
            if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "Unable to open scholar profile"))
            profile = json.optJSONObject("data")?.optJSONObject("member")
            postsLoading = true
            val postResult = client.medicalFeedsRequest("list_feed_posts", JSONObject().put("authorProfileId", id).put("sortBy", "latest").put("limit", 5).put("offset", 0), bridgeToken)
            val postJson = JSONObject(postResult.getOrElse { throw it })
            val postArr = postJson.optJSONObject("data")?.optJSONArray("posts") ?: JSONArray()
            memberPosts = (0 until postArr.length()).mapNotNull { postArr.optJSONObject(it) }
            postsLoading = false
        } catch (e: Exception) { error = e.message ?: "Unable to load profile" }
        finally { profileLoading = false; postsLoading = false }
    }
    suspend fun loadConnections(id: String, direction: String) {
        connectionType = direction; connectionsLoading = true; connections = emptyList()
        try {
            val res = client.medicalFeedsRequest("list_member_connections", JSONObject().put("profileId", id).put("direction", direction).put("limit", 30).put("offset", 0), bridgeToken)
            val json = JSONObject(res.getOrElse { throw it })
            if (!json.optBoolean("ok")) throw IllegalStateException(json.optString("error", "Unable to load connections"))
            val arr = json.optJSONObject("data")?.optJSONArray("members") ?: JSONArray()
            connections = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        } catch (e: Exception) { error = e.message ?: "Unable to load connections" }
        finally { connectionsLoading = false }
    }
    val departments = remember(members) { members.map { it.optString("department", "Department not specified") }.distinct().sorted() }
    val levels = remember(members) { members.map { it.optString("academicLevel", it.optString("academic_level", "Member")) }.distinct().sorted() }
    val filteredMembers = members.filter { (departmentFilter == "All departments" || it.optString("department", "Department not specified") == departmentFilter) && (levelFilter == "All levels" || it.optString("academicLevel", it.optString("academic_level", "Member")) == levelFilter) }
    LaunchedEffect(query) { kotlinx.coroutines.delay(350); if (selected == null) { departmentFilter = "All departments"; levelFilter = "All levels"; loadMembers(query) } }
    LaunchedEffect(initialProfileId) { if (!initialProfileId.isNullOrBlank()) { selected = JSONObject().put("id", initialProfileId); loadProfile(initialProfileId) } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (selected == null) "Community Scholars" else "Scholar Profile") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (selected == null) {
                    OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search scholars") })
                    Text("Registered Medics Study Hub members", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!loading && members.isNotEmpty()) {
                        Text("Department", style = MaterialTheme.typography.labelSmall)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilterChip(departmentFilter == "All departments", { departmentFilter = "All departments" }, label = { Text("All") })
                            departments.forEach { d -> FilterChip(departmentFilter == d, { departmentFilter = d }, label = { Text(d) }) }
                        }
                        Text("Academic level", style = MaterialTheme.typography.labelSmall)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            FilterChip(levelFilter == "All levels", { levelFilter = "All levels" }, label = { Text("All") })
                            levels.forEach { l -> FilterChip(levelFilter == l, { levelFilter = l }, label = { Text(l) }) }
                        }
                        if (departmentFilter != "All departments" || levelFilter != "All levels") TextButton(onClick = { departmentFilter = "All departments"; levelFilter = "All levels" }) { Text("Clear filters") }
                    }
                    if (loading) repeat(4) { FeedCommentSkeleton() }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (!loading && filteredMembers.isEmpty() && error == null) Text("No scholars match these filters. Try clearing the search or filters.")
                    filteredMembers.forEach { m ->
                        Card(onClick = { selected = m; scope.launch { loadProfile(m.optString("id")) } }) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(m.optString("displayName", m.optString("display_name", "Scholar")), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                Text(listOf(m.optString("department"), m.optString("academicLevel", m.optString("academic_level"))).filter { it.isNotBlank() }.joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${m.optInt("followerCount", m.optInt("follower_count"))} followers • ${m.optInt("postCount", m.optInt("post_count"))} posts", style = MaterialTheme.typography.labelSmall)
                                if (!m.optBoolean("isSelf")) TextButton(onClick = { scope.launch { onFollow(m.optString("id")); loadMembers(query) } }) { Text(if (m.optBoolean("viewerFollows", m.optBoolean("viewer_follows"))) "Following" else "Follow") }
                            }
                        }
                    }
                    if (!loading && directoryHasMore) TextButton(onClick = { scope.launch { loadMembers(query, directoryNextOffset, append = true) } }) { Text("Load more scholars") }
                } else {
                    TextButton(onClick = { selected = null; profile = null; error = null; connectionType = ""; scope.launch { loadMembers(query) } }) { Text("← Back to directory") }
                    if (profileLoading) repeat(3) { FeedCommentSkeleton() }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    val p = profile ?: selected
                    if (p != null) {
                        Text(p.optString("displayName", p.optString("display_name", "Scholar")), style = MaterialTheme.typography.titleLarge)
                        Text(listOf(p.optString("department"), p.optString("academicLevel", p.optString("academic_level"))).filter { it.isNotBlank() }.joinToString(" • "))
                        p.optString("specialization").takeIf { it.isNotBlank() }?.let { Text("Specialty: $it") }
                        p.optString("bio").takeIf { it.isNotBlank() }?.let { Text(it) }
                        p.optString("academicInterests", p.optString("academic_interests")).takeIf { it.isNotBlank() }?.let { Text("Interests: $it") }
                        Text("${p.optInt("followerCount", p.optInt("follower_count"))} followers • ${p.optInt("followingCount", p.optInt("following_count"))} following • ${p.optInt("postCount", p.optInt("post_count"))} posts")
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { scope.launch { loadConnections(p.optString("id"), "followers") } }) { Text("Followers") }
                            TextButton(onClick = { scope.launch { loadConnections(p.optString("id"), "following") } }) { Text("Following") }
                        }
                        if (connectionType.isNotBlank()) {
                            Text("${connectionType.replaceFirstChar { it.uppercase() }}", style = MaterialTheme.typography.titleSmall)
                            if (connectionsLoading) repeat(2) { FeedCommentSkeleton() }
                            connections.forEach { member -> Text(member.optString("displayName", member.optString("display_name", "Scholar")) + " • " + member.optString("department"), style = MaterialTheme.typography.bodySmall) }
                        }
                        if (!p.optBoolean("isSelf")) TextButton(onClick = { scope.launch { onFollow(p.optString("id")); loadProfile(p.optString("id")) } }) { Text(if (p.optBoolean("viewerFollows", p.optBoolean("viewer_follows"))) "Following" else "Follow scholar") }
                        Text("Recent community posts", style = MaterialTheme.typography.titleMedium)
                        if (postsLoading) repeat(2) { FeedCommentSkeleton() }
                        if (!postsLoading && memberPosts.isEmpty()) Text("No posts shared yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        memberPosts.forEach { post ->
                            Card { Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(post.optString("title"), fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                                Text(post.optString("content").take(350), style = MaterialTheme.typography.bodySmall)
                                Text(post.optString("createdAt", post.optString("created_at")).take(16).replace("T", " "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
