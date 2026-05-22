package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import com.example.BuildConfig
import com.example.data.DuckDatabase
import com.example.data.DuckRepository
import com.example.data.DuckScan
import com.example.data.DuckSighting
import com.example.data.ForumPost
import com.example.data.ForumComment
import com.example.network.DuckResult
import com.example.network.GeminiContent
import com.example.network.GeminiInlineData
import com.example.network.GeminiPart
import com.example.network.GeminiRequest
import com.example.network.GenerationConfig
import com.example.network.RetrofitClient
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

sealed interface DuckUiState {
    object Idle : DuckUiState
    object Loading : DuckUiState
    data class Success(val result: DuckResult, val localImagePath: String) : DuckUiState
    data class Error(val message: String) : DuckUiState
}

class DuckViewModel(application: Application) : AndroidViewModel(application) {

    private val db = Room.databaseBuilder(
        application,
        DuckDatabase::class.java,
        "duck_species_db"
    ).fallbackToDestructiveMigration().build()

    private val repository = DuckRepository(db.dao)

    // Reactive list of previous identifications
    val previousScans: StateFlow<List<DuckScan>> = repository.allScans
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val previousSightings: StateFlow<List<DuckSighting>> = repository.allSightings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val forumPosts: StateFlow<List<ForumPost>> = repository.allForumPosts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    init {
        // Seed initial interactive forum posts with comments if empty
        viewModelScope.launch {
            try {
                val currentPosts = repository.allForumPosts.first()
                if (currentPosts.isEmpty()) {
                    seedForumData()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private suspend fun seedForumData() = withContext(Dispatchers.IO) {
        val postId1 = "seed_post_1"
        val postId2 = "seed_post_2"
        val postId3 = "seed_post_3"

        val post1 = ForumPost(
            id = postId1,
            authorName = "Ranger Dave @ Wetlands",
            speciesName = "Wood Duck",
            description = "Spotted a group of spectacular Male Wood Ducks nesting near the east marshlands. Their metallic iridescent coloration is absolutely incredible under direct morning light!",
            imageUri = "https://upload.wikimedia.org/wikipedia/commons/8/8e/Wood_Duck_Aix_sponsa_Male_Close_Up_1600px.jpg",
            gpsLocation = "Lat: 45.1220, Lon: -93.1810",
            isHelpRequested = false
        )

        val post2 = ForumPost(
            id = postId2,
            authorName = "Ava Avian Finder",
            speciesName = "Unknown Waterfowl",
            description = "Spotted this beautifully feathered duck swimming near the botanical park pond today! It has peculiar orange fan-like wing sails. Can anyone help with identification?",
            imageUri = "https://upload.wikimedia.org/wikipedia/commons/9/99/Aix_galericulata_-_Mandarin_duck_-_%D7%9E%D7%A0%D7%93%D7%A8%D7%99%D7%9F_%D7%A1%D7%99%D7%A0%D7%99.jpg",
            gpsLocation = "Lat: 45.0012, Lon: -93.2680",
            isHelpRequested = true
        )

        val post3 = ForumPost(
            id = postId3,
            authorName = "Wetland Guardian",
            speciesName = "Mallard Duck",
            description = "The classic Mallard green head plumage has fully matured down by the south creek bank! Observed this drake foraging among wild rice stalks.",
            imageUri = "https://upload.wikimedia.org/wikipedia/commons/a/af/Mallard_with_green_head_cropped.jpg",
            gpsLocation = "Lat: 44.9778, Lon: -93.2650",
            isHelpRequested = false
        )

        // Save seeds
        repository.saveForumPost(post1)
        repository.saveForumPost(post2)
        repository.saveForumPost(post3)

        // Seed peer review comments for help request
        repository.saveForumComment(
            ForumComment(
                id = "comment_1",
                postId = postId2,
                authorName = "Ranger Dave @ Wetlands",
                content = "That is a male Mandarin Duck (Aix galericulata)! They are native to East Asia but escaped specimens occasionally establish local park nesting logs. Outstanding photography!"
            )
        )
        repository.saveForumComment(
            ForumComment(
                id = "comment_2",
                postId = postId2,
                authorName = "Wetland Guardian",
                content = "Agreed! The bright orange sails and blue/purple breast are unmistakable. That's a rare and stellar specimen sighting!"
            )
        )

        // Seed comment for Ranger Dave's post
        repository.saveForumComment(
            ForumComment(
                id = "comment_3",
                postId = postId1,
                authorName = "Ava Avian Finder",
                content = "Stunning detail, Ranger Dave! I will scout the east marshes this weekend."
            )
        )
    }

    // --- My Sightings Operations ---
    fun addSighting(speciesName: String, date: String, time: String, gps: String, notes: String, imagePath: String?) {
        viewModelScope.launch {
            val sighting = DuckSighting(
                id = UUID.randomUUID().toString(),
                speciesName = speciesName,
                dateString = date,
                timeString = time,
                gpsLocation = gps.ifBlank { "Unknown Coordinates" },
                notes = notes,
                imagePath = imagePath,
                timestamp = System.currentTimeMillis()
            )
            repository.saveSighting(sighting)
        }
    }

    fun deleteSighting(sightingId: String) {
        viewModelScope.launch {
            repository.deleteSighting(sightingId)
        }
    }

    fun clearSightings() {
        viewModelScope.launch {
            repository.clearSightings()
        }
    }

    // --- Community Forum Operations ---
    fun createForumPost(author: String, species: String, description: String, imageUri: String?, gps: String?, isHelpRequested: Boolean) {
        viewModelScope.launch {
            val post = ForumPost(
                id = UUID.randomUUID().toString(),
                authorName = author.ifBlank { "Anonymous Birding Scout" },
                speciesName = if (isHelpRequested) "Unknown Waterfowl" else species.ifBlank { "General Waterfowl" },
                description = description,
                imageUri = imageUri,
                gpsLocation = gps?.ifBlank { null },
                isHelpRequested = isHelpRequested,
                timestamp = System.currentTimeMillis()
            )
            repository.saveForumPost(post)
        }
    }

    fun deleteForumPost(postId: String) {
        viewModelScope.launch {
            repository.deleteForumPost(postId)
        }
    }

    fun reportForumPost(postId: String) {
        viewModelScope.launch {
            repository.reportForumPost(postId)
        }
    }

    // --- Forum Comment Thread Operations ---
    fun getCommentsForPost(postId: String): kotlinx.coroutines.flow.Flow<List<ForumComment>> {
        return repository.getCommentsForPost(postId)
    }

    fun addComment(postId: String, author: String, content: String) {
        viewModelScope.launch {
            val comment = ForumComment(
                id = UUID.randomUUID().toString(),
                postId = postId,
                authorName = author.ifBlank { "Anonymous Peer" },
                content = content,
                timestamp = System.currentTimeMillis()
            )
            repository.saveForumComment(comment)
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            repository.deleteForumComment(commentId)
        }
    }

    private val _uiState = MutableStateFlow<DuckUiState>(DuckUiState.Idle)
    val uiState: StateFlow<DuckUiState> = _uiState.asStateFlow()

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val duckResultAdapter = moshi.adapter(DuckResult::class.java)

    /**
     * Identify a duck using a local Device Uri (Gallery/Camera)
     */
    fun identifyFromUri(uri: Uri, context: Context) {
        viewModelScope.launch {
            _uiState.value = DuckUiState.Loading

            try {
                val localFile = saveUriToInternalStorage(uri, context)
                if (localFile == null) {
                    _uiState.value = DuckUiState.Error("Failed to save image locally.")
                    return@launch
                }

                val bitmap = decodeSampledBitmap(localFile.absolutePath, 800, 800)
                if (bitmap == null) {
                    _uiState.value = DuckUiState.Error("Unable to process the image format.")
                    return@launch
                }

                performGeminiIdentification(bitmap, localFile.absolutePath)

            } catch (e: Exception) {
                _uiState.value = DuckUiState.Error("An error occurred: ${e.localizedMessage ?: e.message}")
            }
        }
    }

    /**
     * Identify a duck using a preloaded online sample URL (Ideal for emulators)
     */
    fun identifyFromSampleUrl(urlStr: String, speciesPlaceholder: String, context: Context) {
        viewModelScope.launch {
            _uiState.value = DuckUiState.Loading

            try {
                val localFile = downloadAndSaveSampleImage(urlStr, speciesPlaceholder, context)
                if (localFile == null) {
                    _uiState.value = DuckUiState.Error("Failed to fetch sample image.")
                    return@launch
                }

                val bitmap = BitmapFactory.decodeFile(localFile.absolutePath)
                if (bitmap == null) {
                    _uiState.value = DuckUiState.Error("Could not process downloaded image.")
                    return@launch
                }

                performGeminiIdentification(bitmap, localFile.absolutePath)

            } catch (e: Exception) {
                _uiState.value = DuckUiState.Error("Failed to fetch sample: ${e.localizedMessage ?: e.message}")
            }
        }
    }

    /**
     * core Gemini interaction
     */
    private suspend fun performGeminiIdentification(bitmap: Bitmap, localFilePath: String) {
        withContext(Dispatchers.IO) {
            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
                withContext(Dispatchers.Main) {
                    _uiState.value = DuckUiState.Error(
                        "Please configure your Gemini API Key in the AI Studio Secrets panel. \n\n" +
                        "How to add your key:\n" +
                        "1. Open the Secrets panel in AI Studio.\n" +
                        "2. Add a new variable called GEMINI_API_KEY.\n" +
                        "3. Enter your Gemini API Key as the value."
                    )
                }
                return@withContext
            }

            // Convert Bitmap to base64
            val base64Image = bitmapToBase64(bitmap)

            val promptText = """
                Analyze this photo and determine if it represents a duck, goose, swan, or other waterfowl. 
                If it is a duck or related waterfowl, analyze its features to identify the exact species.
                
                You MUST return your response ONLY as a raw JSON object matching the exact schema below. Do not wrap the output in markdown codeblocks (no ```json or similar). Return only the raw JSON.
                
                Response Schema:
                {
                  "speciesName": "string (the common name of the species, e.g., Mallard, Wood Duck)",
                  "scientificName": "string (scientific name, e.g., Aix sponsa)",
                  "confidenceScore": int (0 to 100 confidence grade of your identification),
                  "description": "string (1-2 sentences highlighting key identifiable visual features of this duck)",
                  "habitat": "string (where this duck typically lives)",
                  "diet": "string (what this duck typically eats)",
                  "funFact": "string (a unique, engaging, and creative fun fact about this duck)",
                  "isDuckOrBird": boolean (true if this image depicts a duck, goose, swan, or similar waterfowl bird. If the image does not show a duck or bird, set this to false)
                }
            """.trimIndent()

            val request = GeminiRequest(
                contents = listOf(
                    GeminiContent(
                        parts = listOf(
                            GeminiPart(text = promptText),
                            GeminiPart(inlineData = GeminiInlineData(mimeType = "image/jpeg", data = base64Image))
                        )
                    )
                ),
                generationConfig = GenerationConfig(responseMimeType = "application/json")
            )

            try {
                val response = RetrofitClient.service.generateContent(apiKey, request)
                val rawJson = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    ?.trim() ?: throw Exception("Empty response received from Gemini.")

                val parsedResult = withContext(Dispatchers.Default) {
                    duckResultAdapter.fromJson(rawJson)
                } ?: throw Exception("Failed to parse Gemini response structure.")

                if (!parsedResult.isDuckOrBird) {
                    withContext(Dispatchers.Main) {
                        _uiState.value = DuckUiState.Error(
                            "This does not appear to be a duck, goose, or swan! " +
                            "Identified as: ${parsedResult.speciesName.ifEmpty { "Unknown Object" }}\n" +
                            "Please upload a photo of a duck to identify its species."
                        )
                    }
                    return@withContext
                }

                // Save to Room DB Journal
                val uniqueId = UUID.randomUUID().toString()
                val scanItem = DuckScan(
                    id = uniqueId,
                    speciesName = parsedResult.speciesName,
                    scientificName = parsedResult.scientificName,
                    confidenceScore = parsedResult.confidenceScore,
                    description = parsedResult.description,
                    habitat = parsedResult.habitat,
                    diet = parsedResult.diet,
                    funFact = parsedResult.funFact,
                    imagePath = localFilePath
                )

                repository.saveScan(scanItem)

                withContext(Dispatchers.Main) {
                    _uiState.value = DuckUiState.Success(parsedResult, localFilePath)
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _uiState.value = DuckUiState.Error(
                        "Gemini analysis failed. \n\n" +
                        "Note: Ensure your GEMINI_API_KEY is configured correctly. \nDetails: ${e.localizedMessage ?: e.message}"
                    )
                }
            }
        }
    }

    /**
     * Delete a scan from local repository
     */
    fun deleteScan(scanId: String) {
        viewModelScope.launch {
            repository.deleteScan(scanId)
        }
    }

    /**
     * Reset UI state to idle
     */
    fun resetUiState() {
        _uiState.value = DuckUiState.Idle
    }

    /**
     * Clear all journal entries
     */
    fun clearJournal() {
        viewModelScope.launch {
            repository.clearJournal()
        }
    }

    // --- Private Helper Utilities ---

    private suspend fun saveUriToInternalStorage(uri: Uri, context: Context): File? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val inputStream = resolver.openInputStream(uri) ?: return@withContext null
            val timeStamp = System.currentTimeMillis()
            val file = File(context.filesDir, "duck_$timeStamp.jpg")
            val outputStream = FileOutputStream(file)
            inputStream.use { input ->
                outputStream.use { output ->
                    input.copyTo(output)
                }
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private suspend fun downloadAndSaveSampleImage(urlStr: String, speciesRef: String, context: Context): File? = withContext(Dispatchers.IO) {
        try {
            val url = URL(urlStr)
            val connection = url.openConnection() as HttpURLConnection
            connection.doInput = true
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.connect()

            val inputStream = connection.inputStream
            val file = File(context.filesDir, "sample_${speciesRef.lowercase().replace(" ", "_")}_${System.currentTimeMillis()}.jpg")
            val outputStream = FileOutputStream(file)
            
            inputStream.use { input ->
                outputStream.use { output ->
                    input.copyTo(output)
                }
            }
            file
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun decodeSampledBitmap(pathName: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(pathName, options)

        options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight)
        options.inJustDecodeBounds = false
        return BitmapFactory.decodeFile(pathName, options)
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val (height: Int, width: Int) = options.outHeight to options.outWidth
        var inSampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2

            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }
}
