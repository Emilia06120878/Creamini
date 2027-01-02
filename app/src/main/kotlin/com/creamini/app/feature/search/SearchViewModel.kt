package com.creamini.app.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.creamini.core.data.prefs.PreferencesRepository
import com.creamini.core.data.repo.CalendarRepository
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.repo.SearchRepository
import com.creamini.core.data.repo.TodoRepository
import com.creamini.core.model.AiModelPresets
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.Folder
import com.creamini.core.model.FolderScope
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.SearchFilter
import com.creamini.core.model.SearchResultItem
import com.creamini.core.model.Tag
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

data class SearchUiState(
    val filter: SearchFilter = SearchFilter(),
    val results: List<SearchResultItem> = emptyList(),
    val history: List<String> = emptyList(),
    val folders: List<Folder> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val availableAiModels: List<String> = AiModelPresets.DEFAULT_MODELS,
    val isSearching: Boolean = false
)

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepo: SearchRepository,
    noteRepo: NoteRepository,
    todoRepo: TodoRepository,
    calendarRepo: CalendarRepository,
    prefsRepo: PreferencesRepository
) : ViewModel() {

    private val filterFlow = MutableStateFlow(SearchFilter())
    private val resultsFlow = MutableStateFlow<List<SearchResultItem>>(emptyList())
    private val isSearching = MutableStateFlow(false)
    private val requestSeq = AtomicLong(0L)
    private var searchJob: Job? = null

    private val availableAiModelsFlow = prefsRepo.preferencesFlow.map { prefs ->
        (AiModelPresets.DEFAULT_MODELS + prefs.customAiModels)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }

    private data class MetaBundle(
        val folders: List<Folder>,
        val tags: List<Tag>,
        val aiModels: List<String>,
        val busy: Boolean
    )

    val uiState: StateFlow<SearchUiState> = combine(
        filterFlow,
        resultsFlow,
        searchRepo.observeHistory(),
        combine(
            combine(noteRepo.observeFolders(FolderScope.MEMO), noteRepo.observeFolders(FolderScope.AI_CHAT)) { a, b -> a + b },
            noteRepo.observeTags(),
            availableAiModelsFlow,
            isSearching
        ) { folders, tags, aiModels, busy ->
            MetaBundle(folders, tags, aiModels, busy)
        }
    ) { filter, results, history, meta ->
        SearchUiState(
            filter = filter,
            results = results,
            history = history,
            folders = meta.folders,
            tags = meta.tags,
            availableAiModels = meta.aiModels,
            isSearching = meta.busy
        )
    }.catch {
        emit(SearchUiState())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    init {
        // Silently re-run active search whenever underlying notes, todos, events, or tags change
        // (e.g. after editing a memo's title and navigating back to Search).
        viewModelScope.launch {
            combine(
                noteRepo.observeMemos(),
                noteRepo.observeAiChats(),
                noteRepo.observeArchived(),
                todoRepo.observeTodos(),
                calendarRepo.observeEvents()
            ) { _, _, _, _, _ -> Unit }
                .combine(noteRepo.observeTags()) { _, _ -> Unit }
                .drop(1)
                .debounce(150L)
                .catch { /* ignore transient DB errors */ }
                .collect {
                    if (filterFlow.value.query.isNotBlank()) {
                        triggerSearch(debounceMs = 0L, showBusy = false, saveHistory = false)
                    }
                }
        }
    }

    fun updateQuery(query: String) {
        if (filterFlow.value.query == query) return
        filterFlow.value = filterFlow.value.copy(query = query)
        triggerSearch(debounceMs = 90L, showBusy = true, saveHistory = false)
    }

    fun submitQuery() {
        val q = filterFlow.value.query.trim()
        if (q.isNotEmpty()) {
            viewModelScope.launch { runCatching { searchRepo.saveHistory(q) } }
        }
        triggerSearch(debounceMs = 0L, showBusy = false, saveHistory = false)
    }

    fun toggleType(type: LinkItemType) {
        val cur = filterFlow.value.targetTypes
        val next = if (type in cur && cur.size > 1) cur - type else cur + type
        filterFlow.value = filterFlow.value.copy(targetTypes = next)
        triggerSearch(debounceMs = 0L, showBusy = true, saveHistory = false)
    }

    fun setColorFilter(color: CardColorKey?) {
        filterFlow.value = filterFlow.value.copy(colorKey = color)
        triggerSearch(debounceMs = 0L, showBusy = true, saveHistory = false)
    }

    fun setAiModelFilter(model: String?) {
        filterFlow.value = filterFlow.value.copy(aiModelTag = model)
        triggerSearch(debounceMs = 0L, showBusy = true, saveHistory = false)
    }

    fun setFolderFilter(folderId: String?) {
        filterFlow.value = filterFlow.value.copy(folderId = folderId)
        triggerSearch(debounceMs = 0L, showBusy = true, saveHistory = false)
    }

    fun toggleTagFilter(tagId: String) {
        val cur = filterFlow.value.tagIds
        val next = if (tagId in cur) cur - tagId else cur + tagId
        filterFlow.value = filterFlow.value.copy(tagIds = next)
        triggerSearch(debounceMs = 0L, showBusy = true, saveHistory = false)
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
        triggerSearch(debounceMs = 0L, showBusy = true, saveHistory = false)
    }

    fun clearAllFilters() {
        filterFlow.value = SearchFilter(query = filterFlow.value.query)
        triggerSearch(debounceMs = 0L, showBusy = true, saveHistory = false)
    }

    fun clearHistory() {
        viewModelScope.launch { runCatching { searchRepo.clearHistory() } }
    }

    private fun triggerSearch(
        debounceMs: Long,
        showBusy: Boolean,
        saveHistory: Boolean
    ) {
        val reqId = requestSeq.incrementAndGet()
        searchJob?.cancel()
        val snapshot = filterFlow.value
        if (snapshot.query.isBlank()) {
            resultsFlow.value = emptyList()
            isSearching.value = false
            return
        }
        if (showBusy) {
            isSearching.value = true
        }
        searchJob = viewModelScope.launch {
            if (debounceMs > 0L) {
                delay(debounceMs)
            }
            val found = runCatching {
                searchRepo.search(snapshot, searchPrivateOnly = false)
            }.getOrElse { emptyList() }
            if (requestSeq.get() == reqId) {
                resultsFlow.value = found
                isSearching.value = false
                if (saveHistory) {
                    runCatching { searchRepo.saveHistory(snapshot.query) }
                }
            }
        }
    }
}
