package com.morrislabs.fabs_store.ui.screens.posts.createflow

import android.content.Context
import android.net.Uri
import com.morrislabs.fabs_store.data.model.PostType

/** Persists the essential post details so Save Draft is a real action. */
class CreatePostDraftStore(context: Context) {
    private val preferences = context.getSharedPreferences("store_create_post_draft", Context.MODE_PRIVATE)

    fun save(draft: CreatePostDraft) {
        preferences.edit()
            .putString("media_uri", draft.mediaUri?.toString())
            .putString("post_type", draft.postType.name)
            .putString("caption", draft.caption)
            .putString("duration", draft.durationMode.name)
            .putFloat("speed", draft.recordingSpeed)
            .putLong("trim_start", draft.trim.startMs)
            .putLong("trim_end", draft.trim.endMs)
            .putString("crop", draft.crop.aspectRatio.name)
            .putString("filter", draft.filter.name)
            .putFloat("filter_intensity", draft.filter.intensity)
            .apply()
    }

    fun load(): CreatePostDraft? {
        val uri = preferences.getString("media_uri", null)?.let(Uri::parse) ?: return null
        return CreatePostDraft(
            mediaUri = uri,
            postType = enumOrDefault(preferences.getString("post_type", null), PostType.VIDEO),
            durationMode = enumOrDefault(preferences.getString("duration", null), DurationMode.S15),
            recordingSpeed = preferences.getFloat("speed", 1f),
            trim = TrimSettings(preferences.getLong("trim_start", 0L), preferences.getLong("trim_end", 15_000L)),
            crop = CropSettings(enumOrDefault(preferences.getString("crop", null), AspectRatioMode.RATIO_9_16)),
            filter = FilterSettings(preferences.getString("filter", "Original") ?: "Original", preferences.getFloat("filter_intensity", 1f)),
            caption = preferences.getString("caption", "") ?: ""
        )
    }

    fun clear() = preferences.edit().clear().apply()

    private inline fun <reified T : Enum<T>> enumOrDefault(value: String?, fallback: T): T =
        value?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: fallback
}
