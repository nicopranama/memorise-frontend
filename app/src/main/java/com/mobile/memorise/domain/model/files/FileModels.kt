package com.mobile.memorise.domain.model.files

data class FileUploadResponse(
    val success: Boolean,
    val message: String,
    val data: FileData?
)

data class FileDetailResponse(
    val success: Boolean,
    val message: String,
    val data: FileData?
)

data class FileData(
    val _id: String,
    val originalname: String,
    val storageKey: String,
    val bucket: String,
    val size: Long,
    val contentType: String,
    val provider: String,
    val ownerId: String,
    val ownerType: String,
    val refModel: String?,
    val refId: String?,
    val status: String,
    val isPublic: Boolean,
    val idempotencyKey: String?,
    val uploadedAt: String,
    val createdAt: String,
    val updatedAt: String,
    val url: String? = null
)

