package com.ace.westconnect

import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class Member(val id: String, val name: String, val klass: String, val role: String, val banned: Boolean)
data class Post(
    val id: String, val board: String, val body: String, val author: String,
    val uid: String, val pinned: Boolean, val created: String, val due: String?, val tag: String?
)

object Wc {
    private const val BASE = "https://wwomsattpwhyddvweutj.supabase.co"
    private const val KEY = "sb_publishable_MyAImVTkCJxN6d0EsT3w3g_A9vxtc-V"

    var token: String? = null
    var uid: String? = null

    fun sha(text: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest(("wc1|" + text).toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }

    private fun call(method: String, path: String, body: String? = null): String {
        val conn = URL(BASE + path).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 15000
        conn.readTimeout = 20000
        conn.setRequestProperty("apikey", KEY)
        conn.setRequestProperty("Accept", "application/json")
        token?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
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
            banned = m.optBoolean("banned", false)
        )
    }

    fun posts(klass: String, board: String?): List<Post> {
        val enc = URLEncoder.encode("eq.$klass", "UTF-8")
        var path = "/rest/v1/posts?select=id,board,body,author,uid,pinned,created_at,due_date,tag" +
            "&class=$enc&order=created_at.desc&limit=60"
        if (board != null) path += "&board=" + URLEncoder.encode("eq.$board", "UTF-8")
        val arr = JSONArray(call("GET", path))
        val list = ArrayList<Post>()
        for (i in 0 until arr.length()) {
            val p = arr.getJSONObject(i)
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
                    tag = if (p.isNull("tag")) null else p.optString("tag")
                )
            )
        }
        return list
    }

    fun post(member: Member, board: String, body: String) {
        val row = JSONObject()
            .put("board", board)
            .put("body", body)
            .put("author", member.name)
            .put("class", member.klass)
        call("POST", "/rest/v1/posts", row.toString())
    }
}
