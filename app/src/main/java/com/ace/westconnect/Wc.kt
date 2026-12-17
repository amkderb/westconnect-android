package com.ace.westconnect

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class Member(val id: String, val name: String, val klass: String, val role: String, val banned: Boolean, val uid: String)

data class Comment(val id: String, val author: String, val body: String, val created: String)

data class Post(
    val id: String, val board: String, val body: String, val author: String,
    val uid: String, val pinned: Boolean, val created: String, val due: String?, val dueTime: String?, val tag: String?,
    val doneNames: List<String>, val myDone: Boolean,
    val counts: Map<String, Int>, val myReaction: String?,
    val poll: List<String>, val votes: Map<Int, Int>, val myVote: Int?
)

object Wc {
    private const val BASE = "https://wwomsattpwhyddvweutj.supabase.co"
    private const val KEY = "sb_publishable_MyAImVTkCJxN6d0EsT3w3g_A9vxtc-V"
    val EMOJIS = listOf("\uD83D\uDC4D", "\uD83D\uDE02", "\u2764\uFE0F", "\uD83D\uDE2E")

    var token: String? = null
    var uid: String? = null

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
        val out = call("POST", "/auth/v1/signup", "{}")
        val json = JSONObject(out)
        val t = json.optString("access_token").ifEmpty {
            json.optJSONObject("session")?.optString("access_token") ?: ""
        }
        if (t.isEmpty()) throw RuntimeException("No session: " + out.take(200))
        token = t
        uid = json.optJSONObject("user")?.optString("id")
            ?: json.optJSONObject("session")?.optJSONObject("user")?.optString("id")
    }

    fun login(name: String, secret: String, useCode: Boolean): String {
        ensureSession()
        val fn = if (useCode) "login_member_code" else "login_member"
        val arg = if (useCode) "p_key_hash" else "p_pass_hash"
        val body = JSONObject().put("p_name", name).put(arg, sha(secret)).toString()
        val raw = call("POST", "/rest/v1/rpc/$fn", body).trim()
        return raw.trim('"')
    }

    fun me(uid: String): Member? {
        val q = URLEncoder.encode("eq.$uid", "UTF-8")
        val arr = JSONArray(call("GET", "/rest/v1/members?select=id,name,class,role,banned&uid=$q&limit=1"))
        if (arr.length() == 0) return null
        val m = arr.getJSONObject(0)
        return Member(
            id = m.getString("id"), name = m.getString("name"),
            klass = m.optString("class", ""), role = m.optString("role", "member"),
            banned = m.optBoolean("banned", false), uid = uid
        )
    }

    fun posts(klass: String, board: String?): List<Post> {
        val enc = URLEncoder.encode("eq.$klass", "UTF-8")
        val meId = uid ?: ""
        var path = "/rest/v1/posts?select=id,board,body,author,uid,pinned,created_at,due_date,due_time,tag," +
            "reactions(uid,emoji),post_done(name,uid),poll_options,post_votes(uid,choice)" +
            "&class=$enc&order=created_at.desc&limit=60"
        if (board == "due") {
            path += "&due_date=not.is.null"
        } else if (board != null) {
            path += "&board=" + URLEncoder.encode("eq.$board", "UTF-8")
        }
        val arr = JSONArray(call("GET", path))
        val list = ArrayList<Post>()
        for (i in 0 until arr.length()) {
            val p = arr.getJSONObject(i)

            val done = ArrayList<String>()
            var mine = false
            val pd = p.optJSONArray("post_done")
            if (pd != null) {
                for (j in 0 until pd.length()) {
                    val o = pd.getJSONObject(j)
                    done.add(o.optString("name", ""))
                    if (meId.isNotEmpty() && o.optString("uid", "") == meId) mine = true
                }
            }

            val counts = HashMap<String, Int>()
            var mineEmoji: String? = null
            val rx = p.optJSONArray("reactions")
            if (rx != null) {
                for (j in 0 until rx.length()) {
                    val o = rx.getJSONObject(j)
                    val e = o.optString("emoji", "")
                    counts[e] = (counts[e] ?: 0) + 1
                    if (meId.isNotEmpty() && o.optString("uid", "") == meId) mineEmoji = e
                }
            }

            val poll = ArrayList<String>()
            val po = p.optJSONArray("poll_options")
            if (po != null) {
                for (j in 0 until po.length()) poll.add(po.optString(j, ""))
            }
            val votes = HashMap<Int, Int>()
            var myVote: Int? = null
            val pv = p.optJSONArray("post_votes")
            if (pv != null) {
                for (j in 0 until pv.length()) {
                    val o = pv.getJSONObject(j)
                    val c = o.optInt("choice", 0)
                    votes[c] = (votes[c] ?: 0) + 1
                    if (meId.isNotEmpty() && o.optString("uid", "") == meId) myVote = c
                }
            }

            list.add(
                Post(
                    id = p.getString("id"),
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
                    poll = poll, votes = votes, myVote = myVote
                )
            )
        }
        return list
    }

    fun post(
        member: Member, board: String, body: String,
        tag: String?, dueDate: String?, dueTime: String?, poll: List<String>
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
        call("POST", "/rest/v1/posts", row.toString())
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
        val arr = JSONArray(call("GET", "/rest/v1/comments?select=id,author,body,created_at" +
            "&post_id=eq.$pid&order=created_at.asc&limit=50"))
        val list = ArrayList<Comment>()
        for (i in 0 until arr.length()) {
            val c = arr.getJSONObject(i)
            list.add(Comment(
                c.optString("id"), c.optString("author"), c.optString("body"), c.optString("created_at")
            ))
        }
        return list
    }

    fun addComment(postId: String, author: String, body: String) {
        call("POST", "/rest/v1/comments",
            JSONObject().put("post_id", postId).put("author", author).put("body", body).toString())
    }
}
