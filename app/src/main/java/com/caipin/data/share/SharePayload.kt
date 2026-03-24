package com.caipin.data.share

import java.util.Base64
import kotlinx.serialization.Serializable

@Serializable
data class SharePayload(
    val v: Int = 1,
    val name: String,
    val notes: String? = null,
    val place: String? = null,
    val tagNames: List<String> = emptyList(),
    /** JPEG bytes, Base64 (NO_WRAP), embedded in JSON. */
    val imageJpegBase64: String,
) {
    companion object {
        fun fromDishFields(
            name: String,
            notes: String?,
            place: String?,
            tagNames: List<String>,
            imageJpeg: ByteArray,
        ): SharePayload =
            SharePayload(
                v = 1,
                name = name,
                notes = notes,
                place = place,
                tagNames = tagNames,
                imageJpegBase64 =
                    Base64.getEncoder().encodeToString(imageJpeg),
            )
    }

    fun imageJpegBytes(): ByteArray =
        Base64.getDecoder().decode(imageJpegBase64)
}
