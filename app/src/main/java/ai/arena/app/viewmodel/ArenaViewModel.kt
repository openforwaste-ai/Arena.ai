package ai.arena.app.viewmodel

import ai.arena.app.data.AppSettings
import ai.arena.app.data.ChatRepository
import ai.arena.app.data.SettingsRepository
import ai.arena.app.data.remote.ArenaClient
import ai.arena.app.data.remote.ArenaModels
import ai.arena.app.data.remote.ChatMessageDto
import ai.arena.app.data.remote.DemoMode
import ai.arena.app.model.AgentSpec
import ai.arena.app.model.ArenaModel
import ai.arena.app.model.ChatMessage
import ai.arena.app.model.Conversation
import ai.arena.app.model.GeneratedImage
import ai.arena.app.model.ProjectType
import ai.arena.app.model.Role
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

class ArenaViewModel(
    private val repository: ChatRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _conversations = MutableStateFlow<List<Conversation>>(emptyList())
    val conversations: StateFlow<List<Conversation>> = _conversations.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _models = MutableStateFlow(ArenaModels.list)
    val models: StateFlow<List<ArenaModel>> = _models.asStateFlow()

    private val _selectedModel = MutableStateFlow("arena-auto")
    val selectedModel: StateFlow<String> = _selectedModel.asStateFlow()

    private val _isStreaming = MutableStateFlow(false)
    val isStreaming: StateFlow<Boolean> = _isStreaming.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _battleA = MutableStateFlow("")
    val battleA: StateFlow<String> = _battleA.asStateFlow()
    private val _battleB = MutableStateFlow("")
    val battleB: StateFlow<String> = _battleB.asStateFlow()
    private val _battleModelA = MutableStateFlow("claude-opus-5-6")
    val battleModelA: StateFlow<String> = _battleModelA.asStateFlow()
    private val _battleModelB = MutableStateFlow("gpt-6-3-astra")
    val battleModelB: StateFlow<String> = _battleModelB.asStateFlow()
    private val _battleStreaming = MutableStateFlow(false)
    val battleStreaming: StateFlow<Boolean> = _battleStreaming.asStateFlow()
    private val _battleError = MutableStateFlow<String?>(null)
    val battleError: StateFlow<String?> = _battleError.asStateFlow()

    private val _projectCode = MutableStateFlow("")
    val projectCode: StateFlow<String> = _projectCode.asStateFlow()
    private val _projectName = MutableStateFlow("My Arena project")
    val projectName: StateFlow<String> = _projectName.asStateFlow()
    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()
    private val _projectError = MutableStateFlow<String?>(null)
    val projectError: StateFlow<String?> = _projectError.asStateFlow()

    private val _generatedImage = MutableStateFlow<GeneratedImage?>(null)
    val generatedImage: StateFlow<GeneratedImage?> = _generatedImage.asStateFlow()
    private val _imageError = MutableStateFlow<String?>(null)
    val imageError: StateFlow<String?> = _imageError.asStateFlow()
    private val _isGeneratingImage = MutableStateFlow(false)
    val isGeneratingImage: StateFlow<Boolean> = _isGeneratingImage.asStateFlow()

    private val _connectionStatus = MutableStateFlow("Not checked")
    val connectionStatus: StateFlow<String> = _connectionStatus.asStateFlow()

    private var chatJob: Job? = null
    private var battleJobs: List<Job> = emptyList()
    private var loadedKey: String? = null

    init {
        settingsRepository.settings
            .onEach { value ->
                _settings.value = value
                _selectedModel.value = value.selectedModel
                if (loadedKey != value.apiKey) {
                    loadedKey = value.apiKey
                    loadModels(value)
                }
            }
            .launchIn(viewModelScope)

        viewModelScope.launch {
            repository.observeConversations().collect { list ->
                _conversations.value = list
                val current = _activeConversationId.value
                if (current == null || list.none { it.id == current }) {
                    if (list.isEmpty()) {
                        val id = repository.createConversation(model = _selectedModel.value)
                        _activeConversationId.value = id
                    } else {
                        _activeConversationId.value = list.first().id
                    }
                }
            }
        }

        _activeConversationId
            .filterNotNull()
            .distinctUntilChanged()
            .onEach { id ->
                repository.observeMessages(id)
                    .onEach { _messages.value = it }
                    .launchIn(viewModelScope)
            }
            .launchIn(viewModelScope)
    }

    private fun loadModels(configuration: AppSettings) {
        if (configuration.apiKey.isBlank()) return
        viewModelScope.launch {
            val ids = runCatching {
                ArenaClient.listModels(configuration.baseUrl, configuration.apiKey)
            }.getOrDefault(emptyList())
            if (ids.isEmpty()) return@launch
            val known = _models.value.associateBy { it.id }.toMutableMap()
            ids.forEach { id ->
                if (id !in known) {
                    known[id] = ArenaModel(id = id, name = id, provider = "Arena API")
                }
            }
            _models.value = known.values.sortedBy { it.provider + it.name }
        }
    }

    fun setSelectedModel(model: String) {
        _selectedModel.value = model
        viewModelScope.launch { settingsRepository.updateSelectedModel(model) }
    }

    fun setImageModel(model: String) {
        viewModelScope.launch { settingsRepository.updateImageModel(model) }
    }

    fun newConversation() {
        viewModelScope.launch {
            val id = repository.createConversation(model = _selectedModel.value)
            _activeConversationId.value = id
            _messages.value = emptyList()
            _error.value = null
        }
    }

    fun selectConversation(id: String) {
        _activeConversationId.value = id
        _messages.value = emptyList()
        _error.value = null
    }

    fun deleteConversation(id: String) {
        viewModelScope.launch {
            repository.deleteConversation(id)
            if (_activeConversationId.value == id) _activeConversationId.value = null
        }
    }

    fun renameConversation(id: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch { repository.renameConversation(id, title.trim()) }
    }

    fun sendMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isStreaming.value) return
        viewModelScope.launch {
            val conversationId = _activeConversationId.value
                ?: repository.createConversation(model = _selectedModel.value).also {
                    _activeConversationId.value = it
                }
            val previous = repository.getMessages(conversationId)
            val model = _selectedModel.value
            repository.addUserMessage(conversationId, text, model)
            val assistantId = repository.addAssistantMessage(conversationId, model)
            _isStreaming.value = true
            _error.value = null
            val context = previous.map { it.toDto() } + ChatMessageDto("user", text)
            val configuration = _settings.value
            chatJob = viewModelScope.launch {
                var full = ""
                try {
                    val stream = if (configuration.apiKey.isBlank()) {
                        DemoMode.stream(model, context)
                    } else {
                        ArenaClient.streamChat(
                            configuration.baseUrl,
                            configuration.apiKey,
                            model,
                            context,
                            configuration.temperature.toDouble(),
                        )
                    }
                    stream.collect { token ->
                        full += token
                        repository.updateMessage(assistantId, full, streaming = true)
                    }
                    if (full.isBlank()) full = "The model returned an empty response."
                    repository.updateMessage(assistantId, full)
                } catch (cancelled: CancellationException) {
                    withContext(NonCancellable) {
                        repository.updateMessage(assistantId, full.ifBlank { "Stopped." })
                    }
                    throw cancelled
                } catch (failure: Exception) {
                    val message = readableError(failure, configuration.apiKey)
                    repository.updateMessage(assistantId, message, error = true)
                    _error.value = message
                } finally {
                    _isStreaming.value = false
                }
            }
        }
    }

    fun stopStreaming() {
        chatJob?.cancel()
    }

    fun startBattle(rawPrompt: String, modelA: String, modelB: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _battleStreaming.value) return
        viewModelScope.launch {
            val conversationId = repository.createConversation(
                title = "Battle: ${prompt.take(42)}",
                model = modelA,
            )
            repository.addUserMessage(conversationId, prompt, modelA)
            val idA = repository.addAssistantMessage(conversationId, modelA)
            val idB = repository.addAssistantMessage(conversationId, modelB)
            val configuration = _settings.value
            val context = listOf(ChatMessageDto("user", prompt))
            _battleA.value = ""
            _battleB.value = ""
            _battleModelA.value = modelA
            _battleModelB.value = modelB
            _battleError.value = null
            _battleStreaming.value = true
            battleJobs = listOf(
                launchBattleStream(conversationId, idA, modelA, context, configuration, true),
                launchBattleStream(conversationId, idB, modelB, context, configuration, false),
            )
            viewModelScope.launch {
                battleJobs.joinAll()
                _battleStreaming.value = false
            }
        }
    }

    private fun launchBattleStream(
        conversationId: String,
        messageId: String,
        model: String,
        context: List<ChatMessageDto>,
        configuration: AppSettings,
        isFirst: Boolean,
    ): Job = viewModelScope.launch {
        var full = ""
        try {
            val stream = if (configuration.apiKey.isBlank()) {
                DemoMode.stream(model, context)
            } else {
                ArenaClient.streamChat(
                    configuration.baseUrl,
                    configuration.apiKey,
                    model,
                    context,
                    configuration.temperature.toDouble(),
                )
            }
            stream.collect { token ->
                full += token
                if (isFirst) _battleA.value = full else _battleB.value = full
                repository.updateMessage(messageId, full, streaming = true)
            }
            if (full.isBlank()) full = "The model returned an empty response."
            repository.updateMessage(messageId, full)
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                repository.updateMessage(messageId, full.ifBlank { "Stopped." })
            }
            throw cancelled
        } catch (failure: Exception) {
            val message = readableError(failure, configuration.apiKey)
            repository.updateMessage(messageId, message, error = true)
            if (isFirst) _battleA.value = message else _battleB.value = message
            _battleError.value = message
        }
    }

    fun stopBattle() {
        battleJobs.forEach { it.cancel() }
    }

    fun generateProject(rawPrompt: String, type: ProjectType) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _isGenerating.value) return
        _isGenerating.value = true
        _projectError.value = null
        _projectCode.value = ""
        _projectName.value = prompt.take(36).ifBlank { "My Arena project" }
        viewModelScope.launch {
            val configuration = _settings.value
            val system = "You are an expert ${type.label.lowercase()} builder. Return a complete, runnable starting project. " +
                "Use clear file names and include setup instructions. Do not use a WebView for an Android app."
            val context = listOf(ChatMessageDto("system", system), ChatMessageDto("user", prompt))
            try {
                val stream = if (configuration.apiKey.isBlank()) {
                    flowOf(DemoMode.projectTemplate(prompt, type.label))
                } else {
                    ArenaClient.streamChat(
                        configuration.baseUrl,
                        configuration.apiKey,
                        _selectedModel.value,
                        context,
                        configuration.temperature.toDouble(),
                    )
                }
                var code = ""
                stream.collect { token ->
                    code += token
                    _projectCode.value = code
                }
                if (code.isBlank()) _projectError.value = "The model returned an empty project."
            } catch (failure: Exception) {
                _projectError.value = readableError(failure, configuration.apiKey)
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun generateImage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _isGeneratingImage.value) return
        _isGeneratingImage.value = true
        _imageError.value = null
        viewModelScope.launch {
            val configuration = _settings.value
            try {
                val image = if (configuration.apiKey.isBlank()) {
                    GeneratedImage(prompt = prompt, demoColors = DemoMode.demoImageColors(prompt))
                } else {
                    runCatching {
                        ArenaClient.generateImage(
                            configuration.baseUrl,
                            configuration.apiKey,
                            configuration.imageModel,
                            prompt,
                        )
                    }.getOrElse { failure ->
                        _imageError.value = "Image API unavailable; showing a demo preview. ${readableError(failure, configuration.apiKey)}"
                        GeneratedImage(prompt = prompt, demoColors = DemoMode.demoImageColors(prompt))
                    }
                }
                _generatedImage.value = image
            } catch (failure: Exception) {
                _imageError.value = readableError(failure, configuration.apiKey)
            } finally {
                _isGeneratingImage.value = false
            }
        }
    }

    fun startAgent(agent: AgentSpec) {
        viewModelScope.launch {
            val id = repository.createConversation(agent.name, _selectedModel.value)
            repository.addSystemMessage(id, agent.systemPrompt)
            _activeConversationId.value = id
            _messages.value = emptyList()
        }
    }

    fun testConnection() {
        val configuration = _settings.value
        if (configuration.apiKey.isBlank()) {
            _connectionStatus.value = "Demo mode — add an API key for live models."
            return
        }
        _connectionStatus.value = "Checking connection…"
        viewModelScope.launch {
            val ids = runCatching {
                ArenaClient.listModels(configuration.baseUrl, configuration.apiKey)
            }.getOrElse { failure ->
                _connectionStatus.value = readableError(failure, configuration.apiKey)
                return@launch
            }
            _connectionStatus.value = if (ids.isEmpty()) {
                "Connected, but no models were returned."
            } else {
                "Connected · ${ids.size} models available."
            }
        }
    }

    fun updateApiKey(value: String) {
        viewModelScope.launch { settingsRepository.updateApiKey(value) }
    }

    fun updateBaseUrl(value: String) {
        viewModelScope.launch { settingsRepository.updateBaseUrl(value) }
    }

    fun updateTemperature(value: Float) {
        viewModelScope.launch { settingsRepository.updateTemperature(value) }
    }

    fun clearError() {
        _error.value = null
    }

    private fun ChatMessage.toDto() = ChatMessageDto(
        role = when (role) {
            Role.System -> "system"
            Role.User -> "user"
            Role.Assistant -> "assistant"
        },
        content = content,
    )

    private fun readableError(failure: Throwable, apiKey: String): String {
        val raw = failure.message ?: failure.javaClass.simpleName
        val safe = if (apiKey.isBlank()) raw else raw.replace(apiKey, "[redacted]")
        return safe.take(600)
    }
}

class ArenaViewModelFactory(
    private val repository: ChatRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ArenaViewModel::class.java)) {
            return ArenaViewModel(repository, settingsRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
