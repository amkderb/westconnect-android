package com.ace.westconnect

import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

fun wcCommentCounts(postIds: List<String>): Map<String, Int> {
    val out = HashMap<String, Int>()
    try {
        val clean = postIds.filter { it.isNotEmpty() }.distinct().take(100)
        if (clean.isEmpty()) return out
        val filter = URLEncoder.encode("(" + clean.joinToString(",") + ")", "UTF-8")
        val conn = URL("https://wwomsattpwhyddvweutj.supabase.co/rest/v1/comments?select=post_id&post_id=in." + filter)
            .openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 15000
        conn.readTimeout = 20000
        conn.setRequestProperty("apikey", "sb_publishable_MyAImVTkCJxN6d0EsT3w3g_A9vxtc-V")
        conn.setRequestProperty("Accept", "application/json")
        val token = Wc.token ?: ""
        if (token.isNotEmpty()) conn.setRequestProperty("Authorization", "Bearer " + token)
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) return out
        val arr = JSONArray(text)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val pid = o.optString("post_id", "")
            if (pid.isNotEmpty()) out[pid] = (out[pid] ?: 0) + 1
        }
    } catch (ex: Exception) {
    }
    return out
}
