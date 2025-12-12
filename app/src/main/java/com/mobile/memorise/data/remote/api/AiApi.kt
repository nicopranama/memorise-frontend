package com.mobile.memorise.data.remote.api

import com.mobile.memorise.domain.model.ai.AiDraftResponse
import com.mobile.memorise.domain.model.ai.AiGenerateRequest
import com.mobile.memorise.domain.model.ai.AiGenerateResponse
import com.mobile.memorise.domain.model.ai.AiSaveDraftRequest
import com.mobile.memorise.domain.model.ai.AiUpdateCardRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PATCH
import retrofit2.http.Path

interface AiApi {
    @POST("ai/generate-flashcards")
    suspend fun generate(@Body request: AiGenerateRequest): Response<AiGenerateResponse>

    @GET("ai/draft/{deckId}")
    suspend fun getDraft(@Path("deckId") deckId: String): Response<AiDraftResponse>

    @PATCH("ai/draft/{deckId}/cards/{cardId}")
    suspend fun updateDraftCard(
        @Path("deckId") deckId: String,
        @Path("cardId") cardId: String,
        @Body request: AiUpdateCardRequest
    ): Response<AiDraftResponse>

    @DELETE("ai/draft/{deckId}/cards/{cardId}")
    suspend fun deleteDraftCard(
        @Path("deckId") deckId: String,
        @Path("cardId") cardId: String
    ): Response<AiDraftResponse>

    @POST("ai/draft/{deckId}/save")
    suspend fun saveDraft(
        @Path("deckId") deckId: String,
        @Body request: AiSaveDraftRequest
    ): Response<AiDraftResponse>
}

