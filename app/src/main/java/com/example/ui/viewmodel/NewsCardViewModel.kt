package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.network.GeminiDirectClient
import com.example.data.network.GeminiHttpException
import com.example.util.MediaSaver
import com.example.util.NewsCardAspectRatio
import com.example.util.NewsCardColorTheme
import com.example.util.NewsCardFontStyle
import com.example.util.NewsCardLayoutStyle
import com.example.util.NewsCardRenderSpec
import com.example.util.NewsCardRenderer
import com.example.util.NewsCardVisualMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class NewsCardStudioUiState(
    val inputText: String = "",
    val isTopicMode: Boolean = true,
    val autoMixStyle: Boolean = true,
    val selectedLayout: NewsCardLayoutStyle = NewsCardLayoutStyle.MIHRAB_ARCH,
    val selectedTheme: NewsCardColorTheme = NewsCardColorTheme.EMERALD_GOLD,
    val selectedFont: NewsCardFontStyle = NewsCardFontStyle.NOTO_SERIF,
    val visualMode: NewsCardVisualMode = NewsCardVisualMode.SCENIC_PHOTO,
    val aspectRatio: NewsCardAspectRatio = NewsCardAspectRatio.PORTRAIT_4_5,
    val brandName: String = NewsCardRenderSpec.DEFAULT_BRAND_NAME,
    val headline: String = "আল্লাহর উপর পূর্ণ ভরসা রাখুন—সবচেয়ে কঠিন রাতের পরই সবচেয়ে সুন্দর ফজর আসে।",
    val subtext: String = "যে হৃদয় সবর ও দোয়ায় স্থির থাকে, মহান আল্লাহ তার জন্য অপ্রত্যাশিত পথ খুলে দেন।",
    val categoryTag: String = "সবর ও তাওয়াক্কুল",
    val highlightWord: String = "ভরসা",
    val lastImagePrompt: String = "Serene realistic twilight photography of majestic mosque domes and minarets silhouetted under a glowing crescent moon and starry deep emerald sky with warm golden horizon light, strictly no people, no cartoons, no text.",
    val artBitmap: Bitmap? = null,
    val renderedCard: Bitmap? = null,
    val isGenerating: Boolean = false,
    val isRegeneratingArt: Boolean = false,
    val isSaving: Boolean = false,
    val generationStatus: String? = null,
    val noticeMessage: String? = null,
    val errorMessage: String? = null,
    val lastSavedUri: Uri? = null,
    val isUsingAiArt: Boolean = false,
    val artworkSeed: Int = 0
)

class NewsCardViewModel(application: Application) : AndroidViewModel(application) {

    private val geminiClient = GeminiDirectClient()

    private val _uiState = MutableStateFlow(NewsCardStudioUiState())
    val uiState: StateFlow<NewsCardStudioUiState> = _uiState.asStateFlow()

    private var generationJob: Job? = null
    private var renderJob: Job? = null
    private var layoutRotationCursor = 0
    private var themeRotationCursor = 0

    init {
        rerenderCurrentCard()
    }

    fun updateInputText(text: String) {
        _uiState.update { it.copy(inputText = text, errorMessage = null) }
    }

    fun setTopicMode(isTopic: Boolean) {
        _uiState.update { it.copy(isTopicMode = isTopic, errorMessage = null) }
    }

    fun toggleAutoMixStyle() {
        _uiState.update { it.copy(autoMixStyle = !it.autoMixStyle) }
    }

    fun selectLayout(style: NewsCardLayoutStyle) {
        _uiState.update { it.copy(selectedLayout = style, lastSavedUri = null) }
        rerenderCurrentCard()
    }

    fun selectTheme(theme: NewsCardColorTheme) {
        _uiState.update { it.copy(selectedTheme = theme, lastSavedUri = null) }
        rerenderCurrentCard()
    }

    fun selectFont(font: NewsCardFontStyle) {
        _uiState.update { it.copy(selectedFont = font, lastSavedUri = null) }
        rerenderCurrentCard()
    }

    fun selectVisualMode(mode: NewsCardVisualMode) {
        if (_uiState.value.visualMode == mode) return
        _uiState.update { it.copy(visualMode = mode, lastSavedUri = null) }
        rerenderCurrentCard()
    }

    fun selectAspectRatio(ratio: NewsCardAspectRatio) {
        if (_uiState.value.aspectRatio == ratio) return
        _uiState.update { it.copy(aspectRatio = ratio, lastSavedUri = null) }
        rerenderCurrentCard()
    }

    /**
     * Instantly cycles to a fresh combination of Layout + Color Theme + Built-in Scenic Backdrop
     * so the user can explore endless professional looks with zero waiting.
     */
    fun shuffleDesignInstantly() {
        layoutRotationCursor = (layoutRotationCursor + 1) % NewsCardLayoutStyle.entries.size
        themeRotationCursor = (themeRotationCursor + 1) % NewsCardColorTheme.entries.size
        val nextLayout = NewsCardLayoutStyle.fromIndex(layoutRotationCursor)
        val nextTheme = NewsCardColorTheme.fromIndex(themeRotationCursor)
        val nextSeed = _uiState.value.artworkSeed + 1
        _uiState.update {
            it.copy(
                selectedLayout = nextLayout,
                selectedTheme = nextTheme,
                artworkSeed = nextSeed,
                lastSavedUri = null
            )
        }
        rerenderCurrentCard()
    }

    fun cycleScenicBackdrop() {
        _uiState.update {
            it.copy(
                artBitmap = null,
                isUsingAiArt = false,
                artworkSeed = it.artworkSeed + 1,
                lastSavedUri = null
            )
        }
        rerenderCurrentCard()
    }

    fun updateHeadline(value: String) {
        _uiState.update { it.copy(headline = value, lastSavedUri = null) }
        rerenderCurrentCard()
    }

    fun updateSubtext(value: String) {
        _uiState.update { it.copy(subtext = value, lastSavedUri = null) }
        rerenderCurrentCard()
    }

    fun updateCategoryTag(value: String) {
        _uiState.update { it.copy(categoryTag = value, lastSavedUri = null) }
        rerenderCurrentCard()
    }

    fun updateHighlightWord(value: String) {
        _uiState.update { it.copy(highlightWord = value, lastSavedUri = null) }
        rerenderCurrentCard()
    }

    fun updateBrandName(value: String) {
        _uiState.update { it.copy(brandName = value, lastSavedUri = null) }
        rerenderCurrentCard()
    }

    fun generateNewsCard(overrideInput: String? = null) {
        val current = _uiState.value
        val promptInput = (overrideInput ?: current.inputText).trim()
        if (promptInput.isBlank()) {
            _uiState.update {
                it.copy(
                    errorMessage = if (it.isTopicMode) {
                        "প্রথমে একটি ইসলামিক টপিক লিখুন (যেমন: সবর ও তাওয়াক্কুল)।"
                    } else {
                        "প্রথমে আপনার বাংলা ইসলামিক লেখাটি পেস্ট বা টাইপ করুন।"
                    }
                )
            }
            return
        }

        if (overrideInput != null) {
            _uiState.update { it.copy(inputText = promptInput) }
        }

        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    generationStatus = "বাংলা ইসলামিক টেক্সট প্রস্তুত হচ্ছে...",
                    errorMessage = null,
                    noticeMessage = null,
                    lastSavedUri = null
                )
            }

            try {
                // Step 1: Generate structured Bengali Islamic postcard copy + scenic photo prompt
                val copy = geminiClient.generateNewsCardCopy(
                    userInput = promptInput,
                    isTopicMode = _uiState.value.isTopicMode
                )

                val nextLayout = if (_uiState.value.autoMixStyle) {
                    layoutRotationCursor = (layoutRotationCursor + 1) % NewsCardLayoutStyle.entries.size
                    val candidate = NewsCardLayoutStyle.fromIndex(layoutRotationCursor)
                    if (candidate == _uiState.value.selectedLayout) {
                        layoutRotationCursor = (layoutRotationCursor + 1) % NewsCardLayoutStyle.entries.size
                        NewsCardLayoutStyle.fromIndex(layoutRotationCursor)
                    } else {
                        candidate
                    }
                } else {
                    _uiState.value.selectedLayout
                }

                val nextTheme = if (_uiState.value.autoMixStyle) {
                    themeRotationCursor = (themeRotationCursor + 1) % NewsCardColorTheme.entries.size
                    val candidate = NewsCardColorTheme.fromIndex(themeRotationCursor)
                    if (candidate == _uiState.value.selectedTheme) {
                        themeRotationCursor = (themeRotationCursor + 1) % NewsCardColorTheme.entries.size
                        NewsCardColorTheme.fromIndex(themeRotationCursor)
                    } else {
                        candidate
                    }
                } else {
                    _uiState.value.selectedTheme
                }

                val nextSeed = _uiState.value.artworkSeed + 1
                val wantsPhoto = _uiState.value.visualMode == NewsCardVisualMode.SCENIC_PHOTO &&
                    nextLayout != NewsCardLayoutStyle.CALLIGRAPHY_POSTCARD

                _uiState.update {
                    it.copy(
                        headline = copy.headline,
                        subtext = copy.subtext,
                        categoryTag = copy.categoryTag,
                        highlightWord = copy.highlightWord,
                        lastImagePrompt = copy.imagePrompt,
                        selectedLayout = nextLayout,
                        selectedTheme = nextTheme,
                        artworkSeed = nextSeed,
                        generationStatus = if (wantsPhoto) {
                            "ন্যাচারাল ইসলামিক ব্যাকগ্রাউন্ড ফটো তৈরি হচ্ছে..."
                        } else {
                            "লাক্সারি পোস্টকার্ড রেন্ডার হচ্ছে..."
                        }
                    )
                }

                // Step 2: Generate human-free realistic scenic photo (skipped in Pure Background mode)
                val artBitmap = if (wantsPhoto) {
                    geminiClient.generateIslamicScenicBitmap(
                        imagePrompt = copy.imagePrompt,
                        colorMoodHint = nextTheme.photoMoodHint
                    ).getOrNull()
                } else {
                    null
                }

                _uiState.update {
                    it.copy(
                        artBitmap = artBitmap,
                        isUsingAiArt = artBitmap != null,
                        generationStatus = "HD পোস্টকার্ড রেন্ডার হচ্ছে...",
                        noticeMessage = if (wantsPhoto && artBitmap == null) {
                            "বিল্ট-ইন ইসলামিক সিনিক ব্যাকগ্রাউন্ড ব্যবহার করা হয়েছে (নতুন ব্যাকগ্রাউন্ড বা থিম বদলে দেখতে পারেন)।"
                        } else {
                            null
                        }
                    )
                }

                // Step 3: Render high-resolution PNG bitmap
                val rendered = renderBitmapOffMain(_uiState.value)
                _uiState.update {
                    it.copy(
                        renderedCard = rendered,
                        isGenerating = false,
                        generationStatus = null
                    )
                }
            } catch (e: GeminiHttpException) {
                val friendly = when (e.statusCode) {
                    401, 403 -> "GEMINI_API_KEY কাজ করছে না বা সীমা শেষ হয়ে গেছে। (${e.message})"
                    429 -> "অনেক দ্রুত রিকোয়েস্ট পাঠানো হয়েছে। কয়েক সেকেন্ড পর আবার চেষ্টা করুন।"
                    else -> e.message
                }
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        generationStatus = null,
                        errorMessage = friendly
                    )
                }
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        generationStatus = null,
                        errorMessage = e.message ?: "পোস্টকার্ড তৈরি করতে সমস্যা হয়েছে। আবার চেষ্টা করুন।"
                    )
                }
            }
        }
    }

    fun regeneratePhotoOnly() {
        val current = _uiState.value
        if (current.isGenerating || current.isRegeneratingArt) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    visualMode = NewsCardVisualMode.SCENIC_PHOTO,
                    isRegeneratingArt = true,
                    generationStatus = "নতুন ন্যাচারাল ইসলামিক ফটো তৈরি হচ্ছে...",
                    errorMessage = null,
                    noticeMessage = null,
                    lastSavedUri = null
                )
            }

            val prompt = current.lastImagePrompt.ifBlank {
                "Serene realistic photography of glowing mosque domes, lantern light, or misty dawn horizon matching '${current.headline}', strictly no people, no cartoons, no text."
            }
            val variationPrompt = "$prompt Create a completely fresh scenic perspective #${current.artworkSeed + 1}."

            val artResult = geminiClient.generateIslamicScenicBitmap(
                imagePrompt = variationPrompt,
                colorMoodHint = current.selectedTheme.photoMoodHint
            )
            val newArt = artResult.getOrNull()
            val nextSeed = current.artworkSeed + 1

            _uiState.update {
                it.copy(
                    artBitmap = newArt,
                    isUsingAiArt = newArt != null,
                    artworkSeed = nextSeed,
                    noticeMessage = if (newArt == null) {
                        "নতুন বিল্ট-ইন ইসলামিক সিনিক ব্যাকগ্রাউন্ড সেট করা হয়েছে।"
                    } else {
                        "নতুন ন্যাচারাল ইসলামিক ফটো যোগ হয়েছে।"
                    }
                )
            }

            val rendered = renderBitmapOffMain(_uiState.value)
            _uiState.update {
                it.copy(
                    renderedCard = rendered,
                    isRegeneratingArt = false,
                    generationStatus = null
                )
            }
        }
    }

    fun saveCardToGallery(onResult: (Boolean, Uri?) -> Unit = { _, _ -> }) {
        val bitmap = _uiState.value.renderedCard ?: return
        if (_uiState.value.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            val uri = MediaSaver.saveBitmapToGallery(
                context = getApplication(),
                bitmap = bitmap,
                filenamePrefix = "JodiSottiHoto"
            )
            _uiState.update {
                it.copy(
                    isSaving = false,
                    lastSavedUri = uri,
                    noticeMessage = if (uri != null) {
                        "গ্যালারিতে (Pictures/UniqueDL) HD ইসলামিক পোস্টকার্ড সেভ হয়েছে!"
                    } else {
                        null
                    },
                    errorMessage = if (uri == null) "পোস্টকার্ড সেভ করা যায়নি।" else null
                )
            }
            onResult(uri != null, uri)
        }
    }

    fun saveAndShareCard(onShareReady: (Uri, String) -> Unit) {
        val current = _uiState.value
        val existingUri = current.lastSavedUri
        val caption = buildString {
            append(current.headline.trim())
            if (current.subtext.isNotBlank()) {
                append("\n\n")
                append(current.subtext.trim())
            }
            append("\n\n— ")
            append(current.brandName.trim().ifBlank { NewsCardRenderSpec.DEFAULT_BRAND_NAME })
        }

        if (existingUri != null) {
            onShareReady(existingUri, caption)
            return
        }

        saveCardToGallery { success, uri ->
            if (success && uri != null) {
                onShareReady(uri, caption)
            }
        }
    }

    private fun rerenderCurrentCard() {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            val snapshot = _uiState.value
            val bitmap = renderBitmapOffMain(snapshot)
            _uiState.update { it.copy(renderedCard = bitmap) }
        }
    }

    private suspend fun renderBitmapOffMain(state: NewsCardStudioUiState): Bitmap =
        withContext(Dispatchers.Default) {
            NewsCardRenderer.render(
                context = getApplication(),
                spec = NewsCardRenderSpec(
                    headline = state.headline,
                    subtext = state.subtext,
                    categoryTag = state.categoryTag,
                    highlightWord = state.highlightWord,
                    brandName = state.brandName,
                    layoutStyle = state.selectedLayout,
                    colorTheme = state.selectedTheme,
                    fontStyle = state.selectedFont,
                    visualMode = state.visualMode,
                    aspectRatio = state.aspectRatio,
                    artBitmap = state.artBitmap,
                    artworkSeed = state.artworkSeed
                )
            )
        }
}
