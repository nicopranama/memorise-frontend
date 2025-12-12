package com.mobile.memorise.data.remote.api

import com.mobile.memorise.domain.model.files.FileDetailResponse
import com.mobile.memorise.domain.model.files.FileUploadResponse
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path

interface FilesApi {
    @Multipart
    @POST("files/upload")
    suspend fun upload(@Part file: MultipartBody.Part): Response<FileUploadResponse>

    @DELETE("files/{id}")
    suspend fun deleteFile(@Path("id") id: String): Response<FileDetailResponse>

    @GET("files/{id}")
    suspend fun getFile(@Path("id") id: String): Response<FileDetailResponse>
}

