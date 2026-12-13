package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.ReelItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class ReelLocalStore(private val context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val reelsDir = File(appContext.filesDir, "reels").apply { mkdirs() }

    fun isBuiltInHidden(): Boolean = prefs.getBoolean(KEY_HIDE_BUILTIN, false)

    fun setBuiltInHidden(hidden: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_BUILTIN, hidden).apply()
    }

    fun loadLocalReels(): List<ReelItem> {
        val raw = prefs.getString(KEY_LOCAL_REELS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val videoUrl = obj.optString("videoUrl")
                    if (videoUrl.startsWith("file://")) {
                        val f = File(Uri.parse(videoUrl).path.orEmpty())
                        if (!f.exists()) continue
                    }
                    add(
                        ReelItem(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            caption = obj.optString("caption"),
                            videoUrl = videoUrl,
                            isBuiltIn = false,
                            active = true,
                            createdByUid = obj.optString("createdByUid", "manager")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveVideoFromPicker(
        sourceUri: Uri,
        title: String,
        caption: String,
        createdByUid: String
    ): ReelItem {
        val reelId = "local_reel_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val destFile = File(reelsDir, "$reelId.mp4")
        appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalStateException("Could not read selected video file.")

        if (!destFile.exists() || destFile.length() == 0L) {
            destFile.delete()
            throw IllegalStateException("Selected video file was empty.")
        }

        val item = ReelItem(
            id = reelId,
            title = title.trim().ifBlank { "Royal Bijay Killa EV Reel" },
            caption = caption.trim(),
            videoUrl = Uri.fromFile(destFile).toString(),
            isBuiltIn = false,
            active = true,
            createdByUid = createdByUid
        )
        val updated = listOf(item) + loadLocalReels().filterNot { it.id == item.id }
        persist(updated)
        return item
    }

    fun saveLocalUrlReel(
        title: String,
        caption: String,
        videoUrl: String,
        createdByUid: String,
        reelId: String = "reel_${System.currentTimeMillis()}"
    ): ReelItem {
        val item = ReelItem(
            id = reelId,
            title = title.trim().ifBlank { "Royal Bijay Killa EV Reel" },
            caption = caption.trim(),
            videoUrl = videoUrl.trim(),
            isBuiltIn = false,
            active = true,
            createdByUid = createdByUid
        )
        val updated = listOf(item) + loadLocalReels().filterNot { it.id == item.id }
        persist(updated)
        return item
    }

    fun deleteLocalReel(reel: ReelItem): List<ReelItem> {
        if (reel.isBuiltIn || reel.id == BUILTIN_REEL_ID) {
            setBuiltInHidden(true)
            return loadLocalReels()
        }
        if (reel.videoUrl.startsWith("file://")) {
            runCatching {
                File(Uri.parse(reel.videoUrl).path.orEmpty()).delete()
            }
        }
        val updated = loadLocalReels().filterNot { it.id == reel.id }
        persist(updated)
        return updated
    }

    fun builtinReel(): ReelItem =
        ReelItem(
            id = BUILTIN_REEL_ID,
            title = "BP Highway EV Van Story Reel",
            caption = "Home pickup & comfortable AC EV service across Kathmandu, Sindhuli, Bardibas & Janakpur.",
            videoUrl = "android.resource://${appContext.packageName}/raw/ev_van_story_reel",
            isBuiltIn = true,
            active = true,
            createdByUid = "system"
        )

    private fun persist(reels: List<ReelItem>) {
        val arr = JSONArray()
        reels.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("caption", r.caption)
                    put("videoUrl", r.videoUrl)
                    put("createdByUid", r.createdByUid)
                }
            )
        }
        prefs.edit().putString(KEY_LOCAL_REELS, arr.toString()).apply()
    }

    companion object {
        const val BUILTIN_REEL_ID = "builtin_ev_story"
        private const val PREFS_NAME = "rbk_reels_store"
        private const val KEY_LOCAL_REELS = "local_reels_json"
        private const val KEY_HIDE_BUILTIN = "hide_builtin_reel"
    }
}
