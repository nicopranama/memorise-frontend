package com.mobile.memorise.domain.model.ai

import com.google.gson.annotations.SerializedName

data class AiGenerateRequest(
    val fileId: String,
    val format: String, // "definition" or "question"
    val cardAmount: Int
)

data class AiGenerateResponse(
    val success: Boolean,
    val message: String,
    val data: AiGenerateData?
)

data class AiGenerateData(
    val deck: AiDeckInfo,
    val cards: List<AiCardItem>
)

data class AiDeckInfo(
    val id: String,
    val name: String,
    val description: String?,
    val isDraft: Boolean,
    val createdAt: String
)

data class AiCardItem(
    val id: String,
    val front: String,
    val back: String
)

data class AiDraftResponse(
    val success: Boolean,
    val message: String,
    val data: AiDraftData?
)

data class AiDraftData(
    @SerializedName("_id") val id: String,
    val name: String,
    val description: String?,
    val userId: String,
    val folderId: String?,
    val isDraft: Boolean,
    val draftData: Any?,
    val cards: List<AiDraftCardData> = emptyList()
)

data class AiDraftCardData(
    @SerializedName("_id") val id: String,
    val front: String,
    val back: String
)

data class AiUpdateCardRequest(
    val front: String,
    val back: String
)

data class AiSaveDraftRequest(
    val folderId: String? = null
)

