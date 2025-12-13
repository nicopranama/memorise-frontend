package com.mobile.memorise.ui.viewmodel

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mobile.memorise.data.remote.api.AiApi
import com.mobile.memorise.data.remote.api.DeckApi
import com.mobile.memorise.data.remote.api.FilesApi
import com.mobile.memorise.domain.model.ai.AiDraftData
import com.mobile.memorise.domain.model.ai.AiGenerateData
import com.mobile.memorise.domain.model.ai.AiGenerateRequest
import com.mobile.memorise.domain.model.ai.AiSaveDraftRequest
import com.mobile.memorise.domain.model.ai.AiUpdateCardRequest
import com.mobile.memorise.domain.model.files.FileData
import com.mobile.memorise.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class AiViewModel @Inject constructor(
    private val aiApi: AiApi,
    private val filesApi: FilesApi,
    private val deckApi: DeckApi,
    private val tokenStore: com.mobile.memorise.data.local.token.TokenStore
) : ViewModel() {

    private val _uploadState = MutableStateFlow<Resource<FileData>>(Resource.Idle())
    val uploadState: StateFlow<Resource<FileData>> = _uploadState

    private val _generateState = MutableStateFlow<Resource<AiGenerateData>>(Resource.Idle())
    val generateState: StateFlow<Resource<AiGenerateData>> = _generateState

    private val _draftState = MutableStateFlow<Resource<AiDraftData>>(Resource.Idle())
    val draftState: StateFlow<Resource<AiDraftData>> = _draftState

    private val _saveState = MutableStateFlow<Resource<AiDraftData>>(Resource.Idle())
    val saveState: StateFlow<Resource<AiDraftData>> = _saveState

    fun resetStates() {
        _uploadState.value = Resource.Idle()
        _generateState.value = Resource.Idle()
        _draftState.value = Resource.Idle()
        _saveState.value = Resource.Idle()
    }

    fun uploadFile(contentResolver: ContentResolver, uri: Uri, mimeType: String?, fileName: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            _uploadState.value = Resource.Loading()
            try {
                // Detect MIME type dengan fallback ke extension-based detection
                val detectedMimeType = detectMimeType(uri, mimeType, fileName)

                val timestamp = System.currentTimeMillis()

                val shouldConvertToJpeg = detectedMimeType
                    ?.lowercase(Locale.getDefault())
                    ?.let { it == "image/heic" || it == "image/heif" }
                    ?: false

                val (payloadBytes, payloadMimeType) = if (shouldConvertToJpeg) {
                    val jpegBytes = convertUriToJpegBytes(contentResolver, uri)
                    if (jpegBytes == null) {
                        _uploadState.value = Resource.Error("Unsupported image format")
                        return@launch
                    }
                    jpegBytes to "image/jpeg"
                } else {
                    val inputStream: InputStream? = contentResolver.openInputStream(uri)
                    if (inputStream == null) {
                        _uploadState.value = Resource.Error("Cannot read file")
                        return@launch
                    }
                    val bytes = inputStream.readBytes()
                    inputStream.close()
                    bytes to (detectedMimeType ?: "application/octet-stream")
                }

                val uploadFileName = if (shouldConvertToJpeg) {
                    val baseName = fileName?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
                    if (baseName != null) {
                        "${baseName}.jpg"
                    } else {
                        "upload_${timestamp}.jpg"
                    }
                } else if (!fileName.isNullOrBlank()) {
                    fileName
                } else {
                    val extension = getFileExtension(uri, fileName)
                        ?: payloadMimeType.let { getExtensionFromMimeType(it) }

                    if (!extension.isNullOrBlank()) {
                        "upload_${timestamp}.${extension}"
                    } else {
                        "upload_${timestamp}"
                    }
                }

                val body = payloadBytes.toRequestBody(payloadMimeType.toMediaTypeOrNull())
                
                val part = MultipartBody.Part.createFormData(
                    "file",
                    uploadFileName,
                    body
                )
                val response = filesApi.upload(part)
                val bodyResp = response.body()
                if (response.isSuccessful && bodyResp?.success == true && bodyResp.data != null) {
                    _uploadState.value = Resource.Success(bodyResp.data)
                } else {
                    _uploadState.value = Resource.Error(bodyResp?.message ?: "Upload failed")
                }
            } catch (e: Exception) {
                _uploadState.value = Resource.Error(e.localizedMessage ?: "Upload error")
            }
        }
    }
    
    /**
     * Detect MIME type dengan prioritas:
     * 1. MIME type dari contentResolver (jika valid)
     * 2. MIME type berdasarkan file extension dari fileName
     * 3. MIME type berdasarkan file extension dari URI
     * 4. Fallback ke application/octet-stream
     */
    private fun detectMimeType(uri: Uri, mimeType: String?, fileName: String?): String? {
        // 1. Cek MIME type dari contentResolver jika valid
        if (!mimeType.isNullOrBlank()) {
            // Validasi bahwa MIME type sesuai dengan file yang diupload
            val extensionFromMime = getExtensionFromMimeType(mimeType)
            val fileExtension = getFileExtension(uri, fileName)
            
            // Jika extension dari MIME type match dengan file extension, gunakan MIME type
            if (extensionFromMime != null && fileExtension != null && 
                extensionFromMime.equals(fileExtension, ignoreCase = true)) {
                return mimeType
            }
        }
        
        // 2. Detect berdasarkan file extension
        val fileExtension = getFileExtension(uri, fileName)
        if (fileExtension != null) {
            val mimeFromExtension = getMimeTypeFromExtension(fileExtension)
            if (mimeFromExtension != null) {
                return mimeFromExtension
            }
        }
        
        // 3. Fallback ke MIME type dari contentResolver jika ada
        if (!mimeType.isNullOrBlank()) {
            return mimeType
        }
        
        // 4. Final fallback
        return "application/octet-stream"
    }
    
    /**
     * Get file extension dari URI atau fileName
     */
    private fun getFileExtension(uri: Uri, fileName: String?): String? {
        // Coba dari fileName dulu
        if (!fileName.isNullOrBlank()) {
            val lastDot = fileName.lastIndexOf('.')
            if (lastDot >= 0 && lastDot < fileName.length - 1) {
                return fileName.substring(lastDot + 1).lowercase(Locale.getDefault())
            }
        }
        
        // Coba dari URI path
        val path = uri.path
        if (!path.isNullOrBlank()) {
            val lastDot = path.lastIndexOf('.')
            if (lastDot >= 0 && lastDot < path.length - 1) {
                return path.substring(lastDot + 1).lowercase(Locale.getDefault())
            }
        }
        
        return null
    }
    
    /**
     * Get MIME type berdasarkan file extension
     */
    private fun getMimeTypeFromExtension(extension: String): String? {
        return when (extension.lowercase(Locale.getDefault())) {
            "pdf" -> "application/pdf"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "bmp" -> "image/bmp"
            "webp" -> "image/webp"
            "heic" -> "image/heic"
            "heif" -> "image/heif"
            "txt" -> "text/plain"
            "rtf" -> "application/rtf"
            "odt" -> "application/vnd.oasis.opendocument.text"
            else -> null
        }
    }
    
    /**
     * Get extension dari MIME type (untuk validasi)
     */
    private fun getExtensionFromMimeType(mimeType: String): String? {
        return when (mimeType.lowercase(Locale.getDefault())) {
            "application/pdf" -> "pdf"
            "application/msword" -> "doc"
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/gif" -> "gif"
            "image/bmp" -> "bmp"
            "image/webp" -> "webp"
            "image/heic" -> "heic"
            "image/heif" -> "heif"
            "text/plain" -> "txt"
            "application/rtf" -> "rtf"
            "application/vnd.oasis.opendocument.text" -> "odt"
            else -> null
        }
    }

    private fun convertUriToJpegBytes(contentResolver: ContentResolver, uri: Uri): ByteArray? {
        val bitmap = decodeBitmapFromUri(contentResolver, uri) ?: return null
        val baos = ByteArrayOutputStream()
        val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, 90, baos)
        if (!ok) return null
        return baos.toByteArray()
    }

    private fun decodeBitmapFromUri(contentResolver: ContentResolver, uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(contentResolver, uri)
                ImageDecoder.decodeBitmap(source)
            } else {
                val inputStream = contentResolver.openInputStream(uri) ?: return null
                inputStream.use { BitmapFactory.decodeStream(it) }
            }
        } catch (e: Exception) {
            null
        }
    }

    fun generate(fileId: String, format: String, cardAmount: Int) {
        viewModelScope.launch {
            _generateState.value = Resource.Loading()
            try {
                val response = aiApi.generate(
                    AiGenerateRequest(fileId = fileId, format = format, cardAmount = cardAmount)
                )
                val body = response.body()
                if (response.isSuccessful && body?.success == true && body.data != null) {
                    // Simpan deckId draft untuk bisa kembali nanti
                    tokenStore.saveLastDraftDeckId(body.data.deck.id)
                    _generateState.value = Resource.Success(body.data)
                } else {
                    _generateState.value = Resource.Error(body?.message ?: "Generate failed")
                }
            } catch (e: Exception) {
                _generateState.value = Resource.Error(e.localizedMessage ?: "Network error")
            }
        }
    }

    fun loadDraft(deckId: String) {
        viewModelScope.launch {
            _draftState.value = Resource.Loading()
            try {
                val response = aiApi.getDraft(deckId)
                val body = response.body()
                if (response.isSuccessful && body?.success == true && body.data != null) {
                    _draftState.value = Resource.Success(body.data)
                } else {
                    _draftState.value = Resource.Error(body?.message ?: "Failed to load draft")
                }
            } catch (e: Exception) {
                _draftState.value = Resource.Error(e.localizedMessage ?: "Network error")
            }
        }
    }

    fun updateDraftCard(deckId: String, cardId: String, front: String, back: String) {
        viewModelScope.launch {
            try {
                val response = aiApi.updateDraftCard(deckId, cardId, AiUpdateCardRequest(front, back))
                val body = response.body()
                if (response.isSuccessful && body?.success == true && body.data != null) {
                    _draftState.value = Resource.Success(body.data)
                } else {
                    _draftState.value = Resource.Error(body?.message ?: "Failed to update card")
                }
            } catch (e: Exception) {
                _draftState.value = Resource.Error(e.localizedMessage ?: "Network error")
            }
        }
    }

    fun deleteDraftCard(deckId: String, cardId: String) {
        viewModelScope.launch {
            try {
                val response = aiApi.deleteDraftCard(deckId, cardId)
                val body = response.body()
                if (response.isSuccessful && body?.success == true && body.data != null) {
                    _draftState.value = Resource.Success(body.data)
                } else {
                    _draftState.value = Resource.Error(body?.message ?: "Failed to delete card")
                }
            } catch (e: Exception) {
                _draftState.value = Resource.Error(e.localizedMessage ?: "Network error")
            }
        }
    }

    fun saveDraft(deckId: String, folderId: String?, newName: String?) {
        viewModelScope.launch {
            _saveState.value = Resource.Loading()
            try {
                // update name if changed
                if (!newName.isNullOrBlank()) {
                    deckApi.updateDeck(deckId, com.mobile.memorise.domain.model.deck.UpdateDeckRequest(name = newName))
                }
                val response = aiApi.saveDraft(deckId, AiSaveDraftRequest(folderId = folderId))
                val body = response.body()
                if (response.isSuccessful && body?.success == true && body.data != null) {
                    // Clear draft deckId setelah save
                    tokenStore.saveLastDraftDeckId(null)
                    _saveState.value = Resource.Success(body.data)
                } else {
                    _saveState.value = Resource.Error(body?.message ?: "Failed to save deck")
                }
            } catch (e: Exception) {
                _saveState.value = Resource.Error(e.localizedMessage ?: "Network error")
            }
        }
    }
}

