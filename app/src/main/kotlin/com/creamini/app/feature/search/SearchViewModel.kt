package com.creamini.app.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.repo.SearchRepository
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.Folder
import com.creamini.core.model.FolderScope
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.SearchFilter
import com.creamini.core.model.SearchResultItem
import com.creamini.core.model.Tag
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val filter: SearchFilter = SearchFilter(),
    val results: List<SearchResultItem> = emptyList(),
    val history: List<String> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val isSearching: Boolean = false
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepo: SearchRepository,
    noteRepo: NoteRepository
) : ViewModel() {

    private val filterFlow = MutableStateFlow(SearchFilter())
    private val resultsFlow = MutableStateFlow<List<SearchResultItem>>(emptyList())
    private val isSearching = MutableStateFlow(false)
    private var searchJob: Job? = null

    val uiState: StateFlow<SearchUiState> = combine(
        filterFlow,
        resultsFlow,
        searchRepo.observeHistory(),
        combine(noteRepo.observeFolders(FolderScope.MEMO), noteRepo.observeFolders(FolderScope.AI_CHAT)) { a, b -> a + b },
        combine(noteRepo.observeTags(), isSearching) { t, busy -> t to busy }
    ) { filter, results, history, folders, (tags, busy) ->
        SearchUiState(
            filter = filter,
            results = results,
            history = history,
            folders = folders,
            tags = tags,
            isSearching = busy
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    fun updateQuery(query: String) {
        filterFlow.value = filterFlow.value.copy(query = query)
        triggerSearch(saveHistory = false)
    }

    fun submitQuery() {
        val q = filterFlow.value.query.trim()
        if (q.isNotEmpty()) {
            viewModelScope.launch { searchRepo.saveHistory(q) }
        }
        triggerSearch(saveHistory = false)
    }

    fun toggleType(type: LinkItemType) {
        val cur = filterFlow.value.targetTypes
        val next = if (type in cur && cur.size > 1) cur - type else cur + type
        filterFlow.value = filterFlow.value.copy(targetTypes = next)
        triggerSearch(false)
    }

    fun setColorFilter(color: CardColorKey?) {
        filterFlow.value = filterFlow.value.copy(colorKey = color)
        triggerSearch(false)
    }

    fun setAiModelFilter(model: String?) {
        filterFlow.value = filterFlow.value.copy(aiModelTag = model)
        triggerSearch(false)
    }

    fun setFolderFilter(folderId: String?) {
        filterFlow.value = filterFlow.value.copy(folderId = folderId)
        triggerSearch(false)
    }

    fun toggleMediaFilter(kind: String) {
        val cur = filterFlow.value
        filterFlow.value = when (kind) {
            "image" -> cur.copy(onlyWithImages = !cur.onlyWithImages)
            "audio" -> cur.copy(onlyWithAudio = !cur.onlyWithAudio)
            "sketch" -> cur.copy(onlyWithSketch = !cur.onlyWithSketch)
            "file" -> cur.copy(onlyWithAttachment = !cur.onlyWithAttachment)
            else -> cur
        }
        triggerSearch(false)
    }

    fun clearHistory() {
        viewModelScope.launch { searchRepo.clearHistory() }
    }

    private fun triggerSearch(saveHistory: Boolean) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            val f = filterFlow.value
            if (f.query.isBlank()) {
                resultsFlow.value = emptyList()
                isSearching.value = false
                return@launch
            }
            isSearching.value = true
            delay(140)
            resultsFlow.value = searchRepo.search(f, searchPrivateOnly = false)
            if (saveHistory) searchRepo.saveHistory(f.query)
            isSearching.value = false
        }
    }
}
