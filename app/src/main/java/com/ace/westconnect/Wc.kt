package com.ace.westconnect

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class Member(val id: String, val name: String, val klass: String, val role: String, val banned: Boolean, val uid: String, val birthday: String? = null)

data class Comment(val id: String, val author: String, val body: String, val created: String, val fileUrl: String? = null, val fileName: String? = null)

data class Post(
    val id: String, val board: String, val body: String, val author: String,
    val uid: String, val pinned: Boolean, val created: String, val due: String?, val dueTime: String?, val tag: String?,
    val doneNames: List<String>, val myDone: Boolean,
    val counts: Map<String, Int>, val myReaction: String?,
    val poll: List<String>, val votes: Map<Int, Int>, val myVote: Int?,
    val fileUrl: String? = null, val fileName: String? = null
)

data class Perm(val key: String, val label: String, val desc: String)

data class Role(
    val name: String,
    val perms: Map<String, Boolean>,
    val builtIn: Boolean,
    val klass: String?
)

data class AdminReport(
    val id: String, val postId: String?, val reporter: String, val reason: String,
    val klass: String?, val status: String, val createdAt: String,
    val postAuthor: String?, val postBody: String?
)

val PERMS = listOf(
    Perm("pin_posts", "Pin posts", "Keep a post at the top of a board"),
    Perm("accept_requests", "Accept requests", "Approve or decline people asking to join"),
    Perm("delete_posts", "Delete posts", "Remove anyone's post, not just their own"),
    Perm("ban_people", "Ban people", "Stop someone reading and posting"),
    Perm("post_announcements", "Post announcements", "Write on the Announcements board"),
    Perm("manage_members", "Change roles", "Give people roles in this class"),
    Perm("edit_roles", "Edit roles", "Make new roles and change what they can do"),
    Perm("all_classes", "Every class", "See and act outside their own class"),
    Perm("view_stats", "Diagnostics", "See the numbers in the Admin screen")
)

val PERM_KEYS = PERMS.map { it.key }

fun roleName(name: String): String = if (name == "subadmin") "sub-admin" else name

fun fallbackRoles(): List<Role> = listOf(
    Role("member", emptyMap(), true, null),
    Role("helper", mapOf("pin_posts" to true, "accept_requests" to true), true, null),
    Role(
        "subadmin",
        mapOf(
            "pin_posts" to true, "accept_requests" to true, "delete_posts" to true,
            "ban_people" to true, "post_announcements" to true, "manage_members" to true,
            "view_stats" to true
        ),
        true, null
    ),
    Role("admin", PERM_KEYS.associateWith { true }, true, null)
)

fun rolePerms(roles: List<Role>, name: String): Map<String, Boolean> {
    val r = roles.firstOrNull { it.name == name }
    if (r != null) return r.perms
    val f = fallbackRoles().firstOrNull { it.name == name }
    return if (f != null) f.perms else emptyMap()
}

fun hasPerm(member: Member, roles: List<Role>, key: String): Boolean {
    if (member.role == "admin") return true
    return rolePerms(roles, member.role)[key] == true
}

fun isSuper(member: Member): Boolean = member.role == "admin"

fun canManage(member: Member, roles: List<Role>): Boolean {
    if (member.role == "admin") return true
    val p = rolePerms(roles, member.role)
    return p["pin_posts"] == true || p["accept_requests"] == true || p["delete_posts"] == true ||
        p["ban_people"] == true || p["post_announcements"] == true || p["manage_members"] == true ||
        p["edit_roles"] == true || p["view_stats"] == true
}

fun canEditRoles(member: Member, roles: List<Role>): Boolean =
    isSuper(member) || hasPerm(member, roles, "edit_roles")

object Wc {
    const val VERSION = "1.8"
    private const val BASE = "https://wwomsattpwhyddvweutj.supabase.co"
    private const val KEY = "sb_publishable_MyAImVTkCJxN6d0EsT3w3g_A9vxtc-V"
    private const val BUCKET = "files"
    private const val MAX_FILE = 5 * 1024 * 1024
    private const val SESSION_PREFS = "westconnect_prefs"
    private const val KEY_TOKEN = "wc_access_token"
    private const val KEY_REFRESH = "wc_refresh_token"
    private const val KEY_UID = "wc_uid"
    val EMOJIS = listOf("\uD83D\uDC4D", "\uD83D\uDE02", "\u2764\uFE0F", "\uD83D\uDE2E")

    var token: String? = null
    var uid: String? = null
    var refreshToken: String? = null
    // Other auth uids this member had before, so old reactions/post_done/votes still count as theirs
    var uidAliases: Set<String> = emptySet()
    @Volatile private var appContext: Context? = null

    fun attach(ctx: Context) {
        appContext = ctx.applicationContext
    }

    fun persistSession(ctx: Context) {
        try {
            val ed = ctx.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE).edit()
            val t = token
            val r = refreshToken
            val u = uid
            if (!t.isNullOrEmpty()) ed.putString(KEY_TOKEN, t) else ed.remove(KEY_TOKEN)
            if (!r.isNullOrEmpty()) ed.putString(KEY_REFRESH, r) else ed.remove(KEY_REFRESH)
            if (!u.isNullOrEmpty()) ed.putString(KEY_UID, u) else ed.remove(KEY_UID)
            ed.apply()
        } catch (e: Exception) {
        }
    }

    fun restoreSession(ctx: Context): Boolean {
        return try {
            val p = ctx.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
            val t = p.getString(KEY_TOKEN, null)
            val u = p.getString(KEY_UID, null)
            val r = p.getString(KEY_REFRESH, null)
            if (!t.isNullOrEmpty()) {
                token = t
                if (!u.isNullOrEmpty()) uid = u
                if (!r.isNullOrEmpty()) refreshToken = r
                true
            } else false
        } catch (e: Exception) {
            false
        }
    }

    fun refreshSession(ctx: Context): Boolean {
        val rt = refreshToken ?: return false
        return try {
            val conn = URL(BASE + "/auth/v1/token?grant_type=refresh_token").openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            conn.doOutput = true
            conn.setRequestProperty("apikey", KEY)
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(JSONObject().put("refresh_token", rt).toString().toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
            if (code !in 200..299) return false
            val json = JSONObject(text)
            val t = json.optString("access_token")
            if (t.isEmpty()) return false
            token = t
            val newRt = json.optString("refresh_token")
            if (newRt.isNotEmpty()) refreshToken = newRt
            val u = json.optJSONObject("user")?.optString("id")
            if (!u.isNullOrEmpty()) uid = u
            persistSession(ctx)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun clearSession(ctx: Context) {
        token = null
        uid = null
        refreshToken = null
        try {
            ctx.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE).edit()
                .remove(KEY_TOKEN).remove(KEY_REFRESH).remove(KEY_UID).apply()
        } catch (e: Exception) {
        }
    }

    fun sha(text: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest(("wc1|" + text).toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }

    private fun call(method: String, path: String, body: String? = null, prefer: String? = null): String {
        val conn = URL(BASE + path).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 15000
        conn.readTimeout = 20000
        conn.setRequestProperty("apikey", KEY)
        conn.setRequestProperty("Accept", "application/json")
        token?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
        prefer?.let { conn.setRequestProperty("Prefer", it) }
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
        if (code !in 200..299) throw RuntimeException("$code $text")
        return text
    }

    fun ensureSession() {
        if (token != null) return
        appContext?.let { c -> if (restoreSession(c)) return }
        val out = call("POST", "/auth/v1/signup", "{}")
        val json = JSONObject(out)
        val t = json.optString("access_token").ifEmpty {
            json.optJSONObject("session")?.optString("access_token") ?: ""
        }
        if (t.isEmpty()) throw RuntimeException("No session: " + out.take(200))
        token = t
        uid = json.optJSONObject("user")?.optString("id")
            ?: json.optJSONObject("session")?.optJSONObject("user")?.optString("id")
        val r = json.optString("refresh_token").ifEmpty {
            json.optJSONObject("session")?.optString("refresh_token") ?: ""
        }
        if (r.isNotEmpty()) refreshToken = r
        appContext?.let { c -> persistSession(c) }
    }

    fun login(name: String, secret: String, useCode: Boolean): String {
        ensureSession()
        val fn = if (useCode) "login_member_code" else "login_member"
        val arg = if (useCode) "p_key_hash" else "p_pass_hash"
        val body = JSONObject().put("p_name", name).put(arg, sha(secret)).toString()
        return try {
            val raw = call("POST", "/rest/v1/rpc/$fn", body).trim()
            raw.trim('"')
        } catch (e: Exception) {
            val c = appContext
            if (c != null && refreshSession(c)) {
                val raw = call("POST", "/rest/v1/rpc/$fn", body).trim()
                raw.trim('"')
            } else {
                throw e
            }
        }
    }

    fun signUp(name: String, klass: String, password: String, passcode: String): String {
        ensureSession()
        val passHash = sha(password)
        val keyHash = sha(passcode)
        val mine = try {
            JSONArray(call("GET", "/rest/v1/members?select=id&uid=eq." + e(uid ?: "") + "&limit=1"))
        } catch (ex: Exception) {
            JSONArray()
        }
        if (mine.length() > 0) {
            val id = mine.getJSONObject(0).optString("id", "")
            val patch = JSONObject()
                .put("name", name)
                .put("class", klass)
                .put("pass_hash", passHash)
                .put("key_hash", keyHash)
            call("PATCH", "/rest/v1/members?id=eq." + e(id), patch.toString(), "return=minimal")
            val fresh = call("POST", "/rest/v1/rpc/my_new_code", "{}").trim().trim('"')
            if (fresh.isNotEmpty() && fresh != "no_member" && fresh != "not_signed_in") return fresh
            throw RuntimeException("Could not make a recovery code")
        }
        val body = JSONObject()
            .put("p_name", name)
            .put("p_class", klass)
            .put("p_pass", passHash)
            .put("p_key", keyHash)
            .toString()
        return call("POST", "/rest/v1/rpc/create_member", body).trim().trim('"')
    }

    fun requestJoin(name: String, klass: String) {
        val row = JSONObject()
            .put("name", name)
            .put("class", klass)
            .put("kind", "join")
            .put("note", "new signup")
        call("POST", "/rest/v1/requests", row.toString())
    }

    fun claimAdmin(code: String): String {
        ensureSession()
        val body = JSONObject().put("code", code).toString()
        val raw = call("POST", "/rest/v1/rpc/claim_admin", body).trim()
        return raw.trim('"')
    }

    private fun dayOrNull(m: JSONObject): String? {
        return try {
            if (m.isNull("birthday")) null else m.optString("birthday", "").trim().ifEmpty { null }
        } catch (ex: Exception) {
            null
        }
    }

    private fun parseArray(raw: String): JSONArray {
        val t = raw.trim()
        if (!t.startsWith("[")) return JSONArray()
        return try {
            JSONArray(t)
        } catch (ex: Exception) {
            JSONArray()
        }
    }

    // Reads the member row with select=* so a missing birthday column cannot 400 the query.
    // Falls back to the plain column list if select=* is refused, and never throws.
    fun me(uid: String): Member? {
        val q = URLEncoder.encode("eq.$uid", "UTF-8")
        val raw = try {
            call("GET", "/rest/v1/members?select=*&uid=$q&limit=1")
        } catch (ex: Exception) {
            try {
                call("GET", "/rest/v1/members?select=id,name,class,role,banned&uid=$q&limit=1")
            } catch (ex2: Exception) {
                return null
            }
        }
        return try {
            val arr = JSONArray(raw)
            if (arr.length() == 0) return null
            val m = arr.optJSONObject(0) ?: return null
            val id = m.optString("id", "")
            if (id.isEmpty()) return null
            Member(
                id = id, name = m.optString("name", ""),
                klass = m.optString("class", ""),
                role = m.optString("role", "member").ifEmpty { "member" },
                banned = m.optBoolean("banned", false), uid = uid, birthday = dayOrNull(m)
            )
        } catch (ex: Exception) {
            null
        }
    }

    fun posts(klass: String, board: String?): List<Post> {
        val enc = URLEncoder.encode("eq.$klass", "UTF-8")
        var path = "/rest/v1/posts?select=id,board,body,author,uid,pinned,created_at,due_date,due_time,tag," +
            "file_url,file_name,reactions(uid,emoji),post_done(name,uid),poll_options,post_votes(uid,choice)" +
            "&class=$enc&order=created_at.desc&limit=60"
        if (board == "due") {
            path += "&due_date=not.is.null"
        } else if (board != null) {
            path += "&board=" + URLEncoder.encode("eq.$board", "UTF-8")
        }
        return parsePosts(call("GET", path))
    }

    fun postsByIds(klass: String, ids: List<String>): List<Post> {
        val clean = ids.filter { it.isNotEmpty() }.distinct().take(100)
        if (clean.isEmpty()) return emptyList()
        val enc = URLEncoder.encode("eq.$klass", "UTF-8")
        val filter = "in." + e("(" + clean.joinToString(",") + ")")
        val path = "/rest/v1/posts?select=id,board,body,author,uid,pinned,created_at,due_date,due_time,tag," +
            "file_url,file_name,reactions(uid,emoji),post_done(name,uid),poll_options,post_votes(uid,choice)" +
            "&class=$enc&id=$filter&order=created_at.desc&limit=60"
        return parsePosts(call("GET", path))
    }

    private fun parsePosts(raw: String): List<Post> {
        val meId = uid ?: ""
        val arr = JSONArray(raw)
        val list = ArrayList<Post>()
        for (i in 0 until arr.length()) {
            val p = arr.optJSONObject(i) ?: continue
            val postId = p.optString("id", "")
            if (postId.isEmpty()) continue

            val myUids = HashSet<String>()
            if (meId.isNotEmpty()) myUids.add(meId)
            for (alias in uidAliases) if (alias.isNotEmpty()) myUids.add(alias)
            val meKey = "__me__"

            val doneByWho = LinkedHashMap<String, String>()
            val pd = p.optJSONArray("post_done")
            if (pd != null) {
                for (j in 0 until pd.length()) {
                    val o = pd.optJSONObject(j) ?: continue
                    val u = o.optString("uid", "")
                    val n = o.optString("name", "")
                    if (u.isEmpty()) continue
                    val key = if (myUids.contains(u)) meKey else u
                    if (key == meKey) {
                        if (u == meId || !doneByWho.containsKey(key)) doneByWho[key] = n
                    } else if (!doneByWho.containsKey(key)) {
                        doneByWho[key] = n
                    }
                }
            }
            val done = ArrayList<String>()
            for (n in doneByWho.values) if (n.isNotEmpty() && !done.contains(n)) done.add(n)
            val mine = doneByWho.containsKey(meKey)

            val rxByWho = LinkedHashMap<String, String>()
            val rx = p.optJSONArray("reactions")
            if (rx != null) {
                for (j in 0 until rx.length()) {
                    val o = rx.optJSONObject(j) ?: continue
                    val u = o.optString("uid", "")
                    val e = o.optString("emoji", "")
                    if (u.isEmpty() || e.isEmpty()) continue
                    val key = if (myUids.contains(u)) meKey else u
                    if (key == meKey) {
                        if (u == meId || !rxByWho.containsKey(key)) rxByWho[key] = e
                    } else if (!rxByWho.containsKey(key)) {
                        rxByWho[key] = e
                    }
                }
            }
            val counts = HashMap<String, Int>()
            var mineEmoji: String? = null
            for ((key, e) in rxByWho) {
                counts[e] = (counts[e] ?: 0) + 1
                if (key == meKey) mineEmoji = e
            }

            val poll = ArrayList<String>()
            val po = p.optJSONArray("poll_options")
            if (po != null) {
                for (j in 0 until po.length()) poll.add(po.optString(j, ""))
            }
            val votesByWho = LinkedHashMap<String, Int>()
            val pv = p.optJSONArray("post_votes")
            if (pv != null) {
                for (j in 0 until pv.length()) {
                    val o = pv.optJSONObject(j) ?: continue
                    val u = o.optString("uid", "")
                    val c = o.optInt("choice", 0)
                    if (u.isEmpty()) continue
                    val key = if (myUids.contains(u)) meKey else u
                    if (key == meKey) {
                        if (u == meId || !votesByWho.containsKey(key)) votesByWho[key] = c
                    } else if (!votesByWho.containsKey(key)) {
                        votesByWho[key] = c
                    }
                }
            }
            val votes = HashMap<Int, Int>()
            var myVote: Int? = null
            for ((key, c) in votesByWho) {
                votes[c] = (votes[c] ?: 0) + 1
                if (key == meKey) myVote = c
            }

            list.add(
                Post(
                    id = postId,
                    board = p.optString("board", "general"),
                    body = p.optString("body", ""),
                    author = p.optString("author", ""),
                    uid = p.optString("uid", ""),
                    pinned = p.optBoolean("pinned", false),
                    created = p.optString("created_at", ""),
                    due = if (p.isNull("due_date")) null else p.optString("due_date"),
                    dueTime = if (p.isNull("due_time")) null else p.optString("due_time"),
                    tag = if (p.isNull("tag")) null else p.optString("tag"),
                    doneNames = done, myDone = mine,
                    counts = counts, myReaction = mineEmoji,
                    poll = poll, votes = votes, myVote = myVote,
                    fileUrl = if (p.isNull("file_url")) null else p.optString("file_url").ifEmpty { null },
                    fileName = if (p.isNull("file_name")) null else p.optString("file_name").ifEmpty { null }
                )
            )
        }
        return list
    }

    fun postsToJson(list: List<Post>): String {
        val arr = JSONArray()
        for (p in list) {
            val o = JSONObject()
            o.put("id", p.id)
            o.put("board", p.board)
            o.put("body", p.body)
            o.put("author", p.author)
            o.put("uid", p.uid)
            o.put("pinned", p.pinned)
            o.put("created_at", p.created)
            o.put("due_date", p.due ?: JSONObject.NULL)
            o.put("due_time", p.dueTime ?: JSONObject.NULL)
            o.put("tag", p.tag ?: JSONObject.NULL)
            o.put("file_url", p.fileUrl ?: JSONObject.NULL)
            o.put("file_name", p.fileName ?: JSONObject.NULL)
            o.put("poll_options", JSONArray(p.poll))
            o.put("doneNames", JSONArray(p.doneNames))
            o.put("myDone", p.myDone)
            val c = JSONObject()
            p.counts.forEach { (k, v) -> c.put(k, v) }
            o.put("counts", c)
            o.put("myReaction", p.myReaction ?: JSONObject.NULL)
            val v = JSONObject()
            p.votes.forEach { (k, n) -> v.put(k.toString(), n) }
            o.put("votes", v)
            o.put("myVote", p.myVote ?: JSONObject.NULL)
            arr.put(o)
        }
        return arr.toString()
    }

    fun postsFromJson(raw: String): List<Post> {
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<Post>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val done = ArrayList<String>()
                val da = o.optJSONArray("doneNames")
                if (da != null) for (j in 0 until da.length()) done.add(da.optString(j, ""))
                val counts = HashMap<String, Int>()
                val cj = o.optJSONObject("counts")
                if (cj != null) {
                    val keys = cj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        counts[k] = cj.optInt(k, 0)
                    }
                }
                val poll = ArrayList<String>()
                val pa = o.optJSONArray("poll_options")
                if (pa != null) for (j in 0 until pa.length()) poll.add(pa.optString(j, ""))
                val votes = HashMap<Int, Int>()
                val vj = o.optJSONObject("votes")
                if (vj != null) {
                    val keys = vj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val choice = k.toIntOrNull()
                        if (choice != null) votes[choice] = vj.optInt(k, 0)
                    }
                }
                list.add(Post(
                    id = o.optString("id", ""),
                    board = o.optString("board", "general"),
                    body = o.optString("body", ""),
                    author = o.optString("author", ""),
                    uid = o.optString("uid", ""),
                    pinned = o.optBoolean("pinned", false),
                    created = o.optString("created_at", ""),
                    due = if (o.isNull("due_date")) null else o.optString("due_date").ifEmpty { null },
                    dueTime = if (o.isNull("due_time")) null else o.optString("due_time").ifEmpty { null },
                    tag = if (o.isNull("tag")) null else o.optString("tag").ifEmpty { null },
                    doneNames = done,
                    myDone = o.optBoolean("myDone", false),
                    counts = counts,
                    myReaction = if (o.isNull("myReaction")) null else o.optString("myReaction").ifEmpty { null },
                    poll = poll,
                    votes = votes,
                    myVote = if (o.isNull("myVote")) null else o.optInt("myVote", 0),
                    fileUrl = if (o.isNull("file_url")) null else o.optString("file_url").ifEmpty { null },
                    fileName = if (o.isNull("file_name")) null else o.optString("file_name").ifEmpty { null }
                ))
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun post(
        member: Member, board: String, body: String,
        tag: String?, dueDate: String?, dueTime: String?, poll: List<String>,
        fileUrl: String? = null, fileName: String? = null
    ) {
        val row = JSONObject()
            .put("board", board)
            .put("body", body)
            .put("author", member.name)
            .put("class", member.klass)
        if (tag != null) row.put("tag", tag)
        if (dueDate != null) {
            row.put("due_date", dueDate)
            if (dueTime != null) row.put("due_time", dueTime)
        }
        if (poll.isNotEmpty()) row.put("poll_options", JSONArray(poll))
        if (fileUrl != null) {
            row.put("file_url", fileUrl)
            row.put("file_name", fileName ?: "file")
        }
        call("POST", "/rest/v1/posts", row.toString())
    }

    private fun encPath(path: String): String =
        path.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    fun publicUrl(raw: String): String {
        val s = raw.trim()
        if (s.startsWith("http://") || s.startsWith("https://")) return s
        return BASE + "/storage/v1/object/public/" + BUCKET + "/" + encPath(s.trimStart('/'))
    }

    // Uploads to the same bucket and path shape the website uses and returns the public URL.
    fun uploadAttachment(bytes: ByteArray, fileName: String, mime: String, klass: String = "class"): String {
        if (bytes.size > MAX_FILE) throw RuntimeException("That file is over 5 MB")
        ensureSession()
        val tok = token ?: throw RuntimeException("No session")
        val baseName = fileName.substringAfterLast('/').substringAfterLast('\\').ifEmpty { "file" }
        val safe = Regex("[^A-Za-z0-9_.\\-]+").replace(baseName, "_")
        val dir = klass.trim().ifEmpty { "class" }
        val path = dir + "/" + System.currentTimeMillis() + "-" + safe
        val encoded = encPath(path)
        val conn = URL(BASE + "/storage/v1/object/" + BUCKET + "/" + encoded).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        conn.doOutput = true
        conn.setRequestProperty("apikey", KEY)
        conn.setRequestProperty("Authorization", "Bearer " + tok)
        conn.setRequestProperty("Content-Type", mime.ifEmpty { "application/octet-stream" })
        conn.setRequestProperty("x-upsert", "false")
        conn.setFixedLengthStreamingMode(bytes.size)
        conn.outputStream.use { it.write(bytes) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
        if (code !in 200..299) throw RuntimeException("Upload failed: $code $text")
        return BASE + "/storage/v1/object/public/" + BUCKET + "/" + encoded
    }

    fun looksLikeAudio(url: String?, name: String?): Boolean {
        val exts = listOf(".m4a", ".mp3", ".wav", ".ogg", ".aac", ".opus")
        val n = (name ?: "").lowercase()
        val u = (url ?: "").substringBefore("?").lowercase()
        return exts.any { n.endsWith(it) || u.endsWith(it) }
    }

    fun looksLikeImage(url: String?, name: String?): Boolean {
        val exts = listOf(".jpg", ".jpeg", ".png", ".gif", ".webp", ".bmp", ".heic")
        val n = (name ?: "").lowercase()
        val u = (url ?: "").substringBefore("?").lowercase()
        return exts.any { n.endsWith(it) || u.endsWith(it) }
    }

    private val imageCache = HashMap<String, Bitmap>()

    fun clearImageCache() {
        synchronized(imageCache) { imageCache.clear() }
    }

    fun fetchImage(url: String): Bitmap? {
        return try {
            val full = publicUrl(url)
            val hit = synchronized(imageCache) { imageCache[full] }
            if (hit != null) return hit
            val conn = URL(full).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            conn.setRequestProperty("Accept", "image/*")
            val code = conn.responseCode
            if (code !in 200..299) return null
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return null
            val bounds = BitmapFactory.Options()
            bounds.inJustDecodeBounds = true
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                while (bounds.outWidth / sample > 1000 || bounds.outHeight / sample > 1000) sample *= 2
            }
            val opts = BitmapFactory.Options()
            opts.inSampleSize = sample
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
            synchronized(imageCache) {
                if (imageCache.size >= 12) imageCache.clear()
                imageCache[full] = bmp
            }
            bmp
        } catch (e: Exception) {
            null
        }
    }

    fun vote(postId: String, choice: Int, wasThis: Boolean) {
        val pid = URLEncoder.encode(postId, "UTF-8")
        if (wasThis) {
            call("DELETE", "/rest/v1/post_votes?post_id=eq.$pid&uid=eq." +
                URLEncoder.encode(uid ?: "", "UTF-8"))
        } else {
            call("POST", "/rest/v1/post_votes",
                JSONObject().put("post_id", postId).put("choice", choice).toString(),
                "resolution=merge-duplicates")
        }
    }

    fun deletePost(id: String) {
        call("DELETE", "/rest/v1/posts?id=eq." + URLEncoder.encode(id, "UTF-8"))
    }

    fun editPost(id: String, body: String, tag: String?, dueDate: String?, dueTime: String?) {
        val row = JSONObject()
            .put("body", body)
            .put("tag", if (tag != null) tag else JSONObject.NULL)
            .put("due_date", if (dueDate != null) dueDate else JSONObject.NULL)
            .put("due_time", if (dueDate != null && dueTime != null) dueTime else JSONObject.NULL)
        call(
            "PATCH", "/rest/v1/posts?id=eq." + URLEncoder.encode(id, "UTF-8"),
            row.toString(), "return=minimal"
        )
    }

    // Calls set_my_birthday(p_b date) if it exists. Never throws: returns ok, bad_date, not_signed_in, no_member or error.
    fun setMyBirthday(date: String): String {
        return try {
            ensureSession()
            val raw = call("POST", "/rest/v1/rpc/set_my_birthday", JSONObject().put("b", date).toString()).trim()
            raw.trim('"')
        } catch (e: Exception) {
            "error"
        }
    }

    fun reactionNames(postId: String, emoji: String): List<String> {
        return try {
            val pid = URLEncoder.encode(postId, "UTF-8")
            val em = URLEncoder.encode(emoji, "UTF-8")
            val arr = parseArray(call("GET", "/rest/v1/reactions?select=uid&post_id=eq.$pid&emoji=eq.$em"))
            val uids = ArrayList<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val u = o.optString("uid", "")
                if (u.isNotEmpty() && !uids.contains(u)) uids.add(u)
            }
            if (uids.isEmpty()) return emptyList()
            val filter = "in." + e("(" + uids.joinToString(",") + ")")
            val marr = parseArray(call("GET", "/rest/v1/members?select=name,uid&uid=$filter"))
            val names = ArrayList<String>()
            for (i in 0 until marr.length()) {
                val o = marr.optJSONObject(i) ?: continue
                val n = o.optString("name", "")
                if (n.isNotEmpty() && !names.contains(n)) names.add(n)
            }
            names
        } catch (ex: Exception) {
            emptyList()
        }
    }

    fun doneNames(postId: String): List<String> {
        return try {
            val pid = URLEncoder.encode(postId, "UTF-8")
            val arr = parseArray(call("GET", "/rest/v1/post_done?select=name&post_id=eq.$pid"))
            val names = ArrayList<String>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val n = o.optString("name", "")
                if (n.isNotEmpty() && !names.contains(n)) names.add(n)
            }
            names
        } catch (ex: Exception) {
            emptyList()
        }
    }

    fun setPinned(postId: String, pinned: Boolean) {
        call(
            "PATCH", "/rest/v1/posts?id=eq." + URLEncoder.encode(postId, "UTF-8"),
            JSONObject().put("pinned", pinned).toString(), "return=minimal"
        )
    }

    fun setDone(postId: String, name: String, wasDone: Boolean) {
        val pid = URLEncoder.encode(postId, "UTF-8")
        if (wasDone) {
            call("DELETE", "/rest/v1/post_done?post_id=eq.$pid&uid=eq." +
                URLEncoder.encode(uid ?: "", "UTF-8"))
        } else {
            call("POST", "/rest/v1/post_done", JSONObject().put("post_id", postId).put("name", name).toString())
        }
    }

    fun setReaction(postId: String, emoji: String, wasThis: Boolean) {
        val pid = URLEncoder.encode(postId, "UTF-8")
        if (wasThis) {
            call("DELETE", "/rest/v1/reactions?post_id=eq.$pid&uid=eq." +
                URLEncoder.encode(uid ?: "", "UTF-8"))
        } else {
            call("POST", "/rest/v1/reactions",
                JSONObject().put("post_id", postId).put("emoji", emoji).toString(),
                "resolution=merge-duplicates")
        }
    }

    fun comments(postId: String): List<Comment> {
        val pid = URLEncoder.encode(postId, "UTF-8")
        val arr = JSONArray(call("GET", "/rest/v1/comments?select=id,author,body,created_at,file_url,file_name" +
            "&post_id=eq.$pid&order=created_at.asc&limit=50"))
        val list = ArrayList<Comment>()
        for (i in 0 until arr.length()) {
            val c = arr.getJSONObject(i)
            list.add(Comment(
                c.optString("id"), c.optString("author"), c.optString("body"), c.optString("created_at"),
                if (c.isNull("file_url")) null else c.optString("file_url").ifEmpty { null },
                if (c.isNull("file_name")) null else c.optString("file_name").ifEmpty { null }
            ))
        }
        return list
    }

    fun addComment(postId: String, author: String, body: String, fileUrl: String? = null, fileName: String? = null) {
        val row = JSONObject().put("post_id", postId).put("author", author).put("body", body)
        if (fileUrl != null) {
            row.put("file_url", fileUrl)
            row.put("file_name", fileName ?: "file")
        }
        call("POST", "/rest/v1/comments", row.toString())
    }

    private fun e(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun permsJson(perms: Map<String, Boolean>): JSONObject {
        val o = JSONObject()
        PERMS.forEach { p -> o.put(p.key, perms[p.key] == true) }
        return o
    }

    fun roles(): List<Role> {
        val arr = JSONArray(call("GET", "/rest/v1/roles?select=name,perms,built_in,class&order=name"))
        val list = ArrayList<Role>()
        for (i in 0 until arr.length()) {
            val r = arr.getJSONObject(i)
            val perms = HashMap<String, Boolean>()
            val po = r.optJSONObject("perms")
            if (po != null) {
                val keys = po.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    if (po.optBoolean(k, false)) perms[k] = true
                }
            }
            val klass = if (r.isNull("class")) null else r.optString("class", "").ifEmpty { null }
            list.add(Role(
                name = r.optString("name", ""),
                perms = perms,
                builtIn = r.optBoolean("built_in", false),
                klass = klass
            ))
        }
        return list
    }

    fun loadRoles(): List<Role> {
        return try {
            val r = roles()
            if (r.isEmpty()) fallbackRoles() else r
        } catch (ex: Exception) {
            fallbackRoles()
        }
    }

    fun adminMembers(): List<Member> {
        val raw = try {
            call("GET", "/rest/v1/members?select=*&order=created_at")
        } catch (ex: Exception) {
            try {
                call("GET", "/rest/v1/members?select=id,name,class,role,banned,approved,ban_reason,uid,created_at&order=created_at")
            } catch (ex2: Exception) {
                return emptyList()
            }
        }
        val list = ArrayList<Member>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                list.add(Member(
                    id = m.optString("id", ""),
                    name = m.optString("name", ""),
                    klass = m.optString("class", ""),
                    role = m.optString("role", "member").ifEmpty { "member" },
                    banned = m.optBoolean("banned", false),
                    uid = m.optString("uid", ""),
                    birthday = dayOrNull(m)
                ))
            }
        } catch (ex: Exception) {
        }
        return list
    }

    fun adminReports(): List<AdminReport> {
        val arr = JSONArray(call("GET", "/rest/v1/reports?select=id,post_id,reporter,reason,class,status,created_at&status=eq.open&order=created_at.desc&limit=30"))
        val raw = ArrayList<AdminReport>()
        val ids = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val r = arr.getJSONObject(i)
            val pid = if (r.isNull("post_id")) null else r.optString("post_id", "").ifEmpty { null }
            if (pid != null) ids.add(pid)
            raw.add(AdminReport(
                id = r.optString("id", ""),
                postId = pid,
                reporter = r.optString("reporter", ""),
                reason = r.optString("reason", ""),
                klass = if (r.isNull("class")) null else r.optString("class", "").ifEmpty { null },
                status = r.optString("status", "open"),
                createdAt = r.optString("created_at", ""),
                postAuthor = null,
                postBody = null
            ))
        }
        if (ids.isEmpty()) return raw
        val unique = ids.distinct()
        val filter = "in." + e("(" + unique.joinToString(",") + ")")
        val parr = JSONArray(call("GET", "/rest/v1/posts?select=id,body,author&id=$filter"))
        val posts = HashMap<String, Pair<String, String>>()
        for (i in 0 until parr.length()) {
            val p = parr.getJSONObject(i)
            posts[p.optString("id", "")] = p.optString("author", "") to p.optString("body", "")
        }
        return raw.map { rep ->
            val p = if (rep.postId != null) posts[rep.postId] else null
            if (p == null) rep else rep.copy(postAuthor = p.first, postBody = p.second)
        }
    }

    private fun updateMember(uid: String, patch: JSONObject) {
        call("PATCH", "/rest/v1/members?uid=eq." + e(uid), patch.toString(), "return=minimal")
    }

    fun setMemberRole(uid: String, role: String) {
        updateMember(uid, JSONObject().put("role", role))
    }

    fun setMemberName(uid: String, name: String) {
        updateMember(uid, JSONObject().put("name", name))
    }

    // Calls the set_my_name RPC (supabase-v19.sql). Returns ok, bad_name, not_signed_in or no_member.
    fun setMyName(newName: String): String {
        ensureSession()
        val body = JSONObject().put("new_name", newName).toString()
        val raw = call("POST", "/rest/v1/rpc/set_my_name", body).trim()
        return raw.trim('"')
    }

    fun setMemberClass(uid: String, klass: String, resetRole: Boolean) {
        val patch = JSONObject().put("class", klass)
        if (resetRole) patch.put("role", "member")
        updateMember(uid, patch)
    }

    fun setBanned(uid: String, banned: Boolean, reason: String?) {
        val patch = JSONObject().put("banned", banned)
        if (banned && reason != null) patch.put("ban_reason", reason)
        else patch.put("ban_reason", JSONObject.NULL)
        updateMember(uid, patch)
    }

    fun deleteMember(uid: String) {
        call("DELETE", "/rest/v1/members?uid=eq." + e(uid), null, "return=minimal")
    }

    fun updateReport(id: String, status: String) {
        call(
            "PATCH", "/rest/v1/reports?id=eq." + e(id),
            JSONObject().put("status", status).toString(), "return=minimal"
        )
    }

    fun logMod(actor: String, action: String, target: String?, klass: String?) {
        try {
            val row = JSONObject()
                .put("actor", actor)
                .put("action", action)
                .put("target", target ?: JSONObject.NULL)
                .put("class", klass ?: JSONObject.NULL)
            call("POST", "/rest/v1/mod_log", row.toString())
        } catch (ex: Exception) {
        }
    }

    fun saveRole(name: String, perms: Map<String, Boolean>, klass: String?) {
        val row = JSONObject()
            .put("perms", permsJson(perms))
            .put("class", klass ?: JSONObject.NULL)
        call("PATCH", "/rest/v1/roles?name=eq." + e(name), row.toString(), "return=minimal")
    }

    fun addRole(name: String, perms: Map<String, Boolean>, klass: String?) {
        val row = JSONObject()
            .put("name", name)
            .put("perms", permsJson(perms))
            .put("built_in", false)
            .put("class", klass ?: JSONObject.NULL)
        call("POST", "/rest/v1/roles", row.toString())
    }

    fun deleteRole(name: String) {
        call("DELETE", "/rest/v1/roles?name=eq." + e(name), null, "return=minimal")
    }
}

