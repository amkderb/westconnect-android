package com.ace.westconnect

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class PendingPost(
    val id: String,
    val klass: String,
    val board: String,
    val body: String,
    val tag: String?,
    val due: String?,
    val dueTime: String?,
    val poll: List<String>,
    val fileName: String?,
    val mime: String?,
    val attachmentPath: String?
)

object PendingStore {
    private const val PREFS = "westconnect_prefs"
    private const val KEY = "pending_posts"

    fun read(ctx: Context): List<PendingPost> {
        return try {
            val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
                ?: return emptyList()
            val arr = JSONArray(raw)
            val out = ArrayList<PendingPost>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val poll = ArrayList<String>()
                val pa = o.optJSONArray("poll")
                if (pa != null) {
                    for (j in 0 until pa.length()) poll.add(pa.optString(j, ""))
                }
                out.add(
                    PendingPost(
                        id = o.optString("id", ""),
                        klass = o.optString("klass", ""),
                        board = o.optString("board", "general"),
                        body = o.optString("body", ""),
                        tag = if (o.isNull("tag")) null else o.optString("tag", "").ifEmpty { null },
                        due = if (o.isNull("due")) null else o.optString("due", "").ifEmpty { null },
                        dueTime = if (o.isNull("dueTime")) null else o.optString("dueTime", "").ifEmpty { null },
                        poll = poll,
                        fileName = if (o.isNull("fileName")) null else o.optString("fileName", "").ifEmpty { null },
                        mime = if (o.isNull("mime")) null else o.optString("mime", "").ifEmpty { null },
                        attachmentPath = if (o.isNull("attachmentPath")) null else o.optString("attachmentPath", "").ifEmpty { null }
                    )
                )
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun save(ctx: Context, list: List<PendingPost>) {
        try {
            val arr = JSONArray()
            for (p in list) {
                val o = JSONObject()
                o.put("id", p.id)
                o.put("klass", p.klass)
                o.put("board", p.board)
                o.put("body", p.body)
                o.put("tag", p.tag ?: JSONObject.NULL)
                o.put("due", p.due ?: JSONObject.NULL)
                o.put("dueTime", p.dueTime ?: JSONObject.NULL)
                o.put("poll", JSONArray(p.poll))
                o.put("fileName", p.fileName ?: JSONObject.NULL)
                o.put("mime", p.mime ?: JSONObject.NULL)
                o.put("attachmentPath", p.attachmentPath ?: JSONObject.NULL)
                arr.put(o)
            }
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY, arr.toString()).apply()
        } catch (e: Exception) {
        }
    }

    fun add(ctx: Context, item: PendingPost, bytes: ByteArray?) {
        var path: String? = item.attachmentPath
        try {
            if (bytes != null && bytes.isNotEmpty()) {
                val f = File(ctx.filesDir, "pending_" + item.id + ".bin")
                f.writeBytes(bytes)
                path = f.absolutePath
            }
        } catch (e: Exception) {
            path = null
        }
        val cur = read(ctx).toMutableList()
        cur.add(item.copy(attachmentPath = path))
        save(ctx, cur)
    }

    fun remove(ctx: Context, id: String, attachmentPath: String?) {
        try {
            save(ctx, read(ctx).filter { it.id != id })
        } catch (e: Exception) {
        }
        try {
            if (!attachmentPath.isNullOrEmpty()) File(attachmentPath).delete()
        } catch (e: Exception) {
        }
    }

    fun clear(ctx: Context) {
        try {
            for (p in read(ctx)) {
                if (!p.attachmentPath.isNullOrEmpty()) {
                    try {
                        File(p.attachmentPath).delete()
                    } catch (e: Exception) {
                    }
                }
            }
        } catch (e: Exception) {
        }
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
        } catch (e: Exception) {
        }
    }
}
