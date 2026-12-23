package app.winkgram.data.tdlib

import android.content.Context
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.reflect.Proxy
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties

sealed interface TdAuthState {
    data object Initializing : TdAuthState
    data object WaitPhoneNumber : TdAuthState
    data object WaitCode : TdAuthState
    data object WaitPassword : TdAuthState
    data object Ready : TdAuthState
    data class Error(val message: String) : TdAuthState
}

data class TdChat(
    val id: Long,
    val title: String,
    val unreadCount: Int,
    val lastMessage: String,
    val lastMessageDate: Int
)

data class TdMessage(
    val id: Long,
    val chatId: Long,
    val text: String,
    val date: Int,
    val outgoing: Boolean,
    val senderKey: String? = null,
    val media: TdMedia? = null
)
data class TdMedia(val kind: String, val fileId: Int, val size: Long, val name: String = "", val thumbId: Int? = null)

/**
 * Runtime bridge to the generated TDLib Java/JNI API supplied by the prebuilt AAR.
 */
class TdLibClient private constructor(context: Context, private val config: TdLibConfig) {
    private val appContext = context.applicationContext
    private val _authState = MutableStateFlow<TdAuthState>(TdAuthState.Initializing)
    val authState: StateFlow<TdAuthState> = _authState.asStateFlow()

    private val _chats = MutableStateFlow<List<TdChat>>(emptyList())
    val chats: StateFlow<List<TdChat>> = _chats.asStateFlow()

    private val _messages = MutableStateFlow<Map<Long, List<TdMessage>>>(emptyMap())
    val messages: StateFlow<Map<Long, List<TdMessage>>> = _messages.asStateFlow()

    internal val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    fun clearError() { _error.value = null }
    internal val _peers = MutableStateFlow<Map<String, Peer>>(emptyMap())
    val peers: StateFlow<Map<String, Peer>> = _peers.asStateFlow()

    @Volatile private var client: Any? = null
    @Volatile private var started = false

    companion object {
        @Volatile private var instance: TdLibClient? = null

        fun getInstance(context: Context, config: TdLibConfig): TdLibClient =
            instance ?: synchronized(this) {
                instance ?: TdLibClient(context.applicationContext, config).also { instance = it }
            }
    }

    @Synchronized
    fun start() {
        if (started || client != null) return
        if (!config.isConfigured) {
            _authState.value = TdAuthState.Error("Telegram API ID/HASH не настроены в сборке.")
            return
        }
        try {
            System.loadLibrary("tdjni")
            val clientClass = Class.forName("org.drinkless.tdlib.Client")
            val resultHandlerClass = Class.forName("org.drinkless.tdlib.Client\$ResultHandler")
            val exceptionHandlerClass = Class.forName("org.drinkless.tdlib.Client\$ExceptionHandler")

            val updateHandler = callback(resultHandlerClass) { update -> handleUpdate(update) }
            val exceptionHandler = callback(exceptionHandlerClass) { error ->
                val message = (error as? Throwable)?.message ?: "TDLib callback error"
                _authState.value = TdAuthState.Error(message)
            }
            val create = clientClass.methods.first { it.name == "create" && it.parameterCount == 3 }
            val createdClient = create.invoke(null, updateHandler, exceptionHandler, exceptionHandler)
                ?: throw IllegalStateException("TDLib вернула пустой Client")
            client = createdClient
            started = true
            send("SetLogVerbosityLevel", mapOf("newVerbosityLevel" to 0))
        } catch (error: Throwable) {
            client = null
            started = false
            _authState.value = TdAuthState.Error(
                "Не удалось запустить официальный TDLib: ${error.cause?.message ?: error.message ?: error.javaClass.simpleName}"
            )
        }
    }

    fun submitPhoneNumber(phone: String) {
        if (phone.isBlank()) return
        val settings = newApi("PhoneNumberAuthenticationSettings")
        send("SetAuthenticationPhoneNumber", mapOf("phoneNumber" to phone.trim(), "settings" to settings))
    }

    fun submitCode(code: String) {
        if (code.isBlank()) return
        send("CheckAuthenticationCode", mapOf("code" to code.trim()))
    }

    fun submitPassword(password: String) {
        if (password.isBlank()) return
        send("CheckAuthenticationPassword", mapOf("password" to password))
    }

    fun loadHistory(chatId: Long, limit: Int = 50) {
        send(
            "GetChatHistory",
            mapOf(
                "chatId" to chatId,
                "fromMessageId" to 0L,
                "offset" to 0,
                "limit" to limit,
                "onlyLocal" to false
            )
        ) { result ->
            if (result != null && result.javaClass.simpleName == "Messages") {
                val items = (result.javaClass.getField("messages").get(result) as? Array<*>)?.mapNotNull(::toMessage).orEmpty()
                _messages.value = _messages.value + (chatId to items.sortedBy { it.date })
            }
        }
    }

    fun sendText(chatId: Long, text: String) {
        val body = text.trim()
        if (body.isEmpty()) return
        val entityType = Class.forName("org.drinkless.tdlib.TdApi\$TextEntity")
        val emptyEntities = java.lang.reflect.Array.newInstance(entityType, 0)
        val formatted = newApi("FormattedText", mapOf("text" to body, "entities" to emptyEntities))
        val content = newApi(
            "InputMessageText",
            mapOf("text" to formatted, "linkPreviewOptions" to null, "clearDraft" to false)
        )
        send(
            "SendMessage",
            mapOf(
                "chatId" to chatId,
                "topicId" to null,
                "replyTo" to null,
                "options" to null,
                "replyMarkup" to null,
                "inputMessageContent" to content
            )
        )
    }

    private fun handleUpdate(update: Any?) {
        if (update == null) return
        when (update.javaClass.simpleName) {
            "UpdateAuthorizationState" -> {
                val state = update.javaClass.getField("authorizationState").get(update)
                when (state.javaClass.simpleName) {
                    "AuthorizationStateWaitTdlibParameters" -> configureTdLib()
                    "AuthorizationStateWaitPhoneNumber" -> _authState.value = TdAuthState.WaitPhoneNumber
                    "AuthorizationStateWaitCode" -> _authState.value = TdAuthState.WaitCode
                    "AuthorizationStateWaitPassword" -> _authState.value = TdAuthState.WaitPassword
                    "AuthorizationStateReady" -> {
                        _authState.value = TdAuthState.Ready
                        loadChats()
                    }
                    "AuthorizationStateLoggingOut", "AuthorizationStateClosing" ->
                        _authState.value = TdAuthState.Initializing
                    "AuthorizationStateClosed" -> _authState.value = TdAuthState.Error("Сеанс TDLib закрыт.")
                }
            }
            "UpdateMessageSendSucceeded", "UpdateMessageSendFailed" -> {
                val parsed = toMessage(update.obj("message")) ?: return
                val old = update.obj("oldMessageId") as? Long
                val list = _messages.value[parsed.chatId].orEmpty().filterNot { it.id == old || it.id == parsed.id }
                val failed = update.javaClass.simpleName.endsWith("Failed")
                _messages.value = _messages.value + (parsed.chatId to if (failed) list else list + parsed)
                if (failed) _error.value = humanError(update.obj("error")?.obj("message") as? String)
            }
            "UpdateNewChat" -> {
                val chat = update.javaClass.getField("chat").get(update)
                upsertChat(toChat(chat))
            }
            "UpdateChatTitle", "UpdateChatLastMessage", "UpdateChatReadInbox" -> {
                val id = update.javaClass.getField("chatId").getLong(update)
                send("GetChat", mapOf("chatId" to id)) { result -> if (result != null) upsertChat(toChat(result)) }
            }
            "UpdateNewMessage" -> {
                val message = update.javaClass.getField("message").get(update)
                val parsed = toMessage(message) ?: return
                val current = _messages.value[parsed.chatId].orEmpty().filterNot { it.id == parsed.id }
                _messages.value = _messages.value + (parsed.chatId to (current + parsed).sortedBy { it.date })
                send("GetChat", mapOf("chatId" to parsed.chatId)) { result -> if (result != null) upsertChat(toChat(result)) }
            }
        }
    }

    private fun configureTdLib() {
        val files = appContext.filesDir
        val parameters = mapOf(
            "useTestDc" to false,
            "databaseDirectory" to files.resolve("tdlib-db").absolutePath,
            "filesDirectory" to files.resolve("tdlib-files").absolutePath,
            "databaseEncryptionKey" to DatabaseKeyStore(appContext).getOrCreate(),
            "useFileDatabase" to true,
            "useChatInfoDatabase" to true,
            "useMessageDatabase" to true,
            "useSecretChats" to false,
            "apiId" to config.apiId,
            "apiHash" to config.apiHash,
            "systemLanguageCode" to (appContext.resources.configuration.locales[0]?.language ?: "en"),
            "deviceModel" to Build.MODEL.orEmpty(),
            "systemVersion" to "Android ${Build.VERSION.RELEASE}",
            "applicationVersion" to "Winkgram 0.1.0",
        )
        send("SetTdlibParameters", parameters)
    }

    private fun loadChats() {
        val mainList = newApi("ChatListMain")
        send("LoadChats", mapOf("chatList" to mainList, "limit" to 100)) {
            send("GetChats", mapOf("chatList" to mainList, "limit" to 100)) { result ->
                if (result != null && result.javaClass.simpleName == "Chats") {
                    val ids = result.javaClass.getField("chatIds").get(result) as? LongArray ?: return@send
                    ids.forEach { id ->
                        send("GetChat", mapOf("chatId" to id)) { chat ->
                            if (chat != null) upsertChat(toChat(chat))
                        }
                    }
                }
            }
        }
    }

    private fun toChat(value: Any): TdChat? = runCatching {
        val id = value.javaClass.getField("id").getLong(value)
        val title = value.javaClass.getField("title").get(value) as? String ?: "Чат"
        val unread = runCatching { value.javaClass.getField("unreadCount").getInt(value) }.getOrDefault(0)
        val last = runCatching { value.javaClass.getField("lastMessage").get(value) }.getOrNull()
        val text = last?.let { messageText(it) }.orEmpty()
        val date = last?.let { runCatching { it.javaClass.getField("date").getInt(it) }.getOrDefault(0) } ?: 0
        TdChat(id, title, unread, text, date)
    }.getOrNull()

    private fun toMessage(value: Any?): TdMessage? = runCatching {
        if (value == null) return null
        val id = value.javaClass.getField("id").getLong(value)
        val chatId = value.javaClass.getField("chatId").getLong(value)
        val date = value.javaClass.getField("date").getInt(value)
        val outgoing = value.javaClass.getField("isOutgoing").getBoolean(value)
        TdMessage(id, chatId, messageText(value), date, outgoing, senderKey(value.obj("senderId")), media(value))
    }.getOrNull()

    private fun messageText(message: Any): String {
        val caption = message.obj("content")?.obj("caption")?.obj("text") as? String
        if (!caption.isNullOrBlank()) return caption
        val content = runCatching { message.javaClass.getField("content").get(message) }.getOrNull() ?: return ""
        return when (content.javaClass.simpleName) {
            "MessageText" -> {
                val formatted = content.javaClass.getField("text").get(content)
                formatted.javaClass.getField("text").get(formatted) as? String ?: ""
            }
            "MessagePhoto" -> "📷 Фото"
            "MessageVideo" -> "🎬 Видео"
            "MessageDocument" -> "📎 Документ"
            "MessageVoiceNote" -> "🎤 Голосовое сообщение"
            else -> ""
        }
    }

    private fun upsertChat(chat: TdChat?) {
        if (chat == null) return
        _chats.value = (_chats.value.filterNot { it.id == chat.id } + chat)
            .sortedWith(compareByDescending<TdChat> { it.lastMessageDate }.thenBy { it.title.lowercase() })
    }

    internal fun newApi(name: String, fields: Map<String, Any?> = emptyMap()): Any {
        val type = Class.forName("org.drinkless.tdlib.TdApi\$$name")
        val instance = type.getDeclaredConstructor().newInstance()
        fields.forEach { (fieldName, value) ->
            runCatching { type.getField(fieldName).set(instance, value) }
                .getOrElse { throw IllegalStateException("TDLib API field $name.$fieldName is not available", it) }
        }
        return instance
    }

    internal fun send(name: String, fields: Map<String, Any?> = emptyMap(), onError: ((String) -> Unit)? = null, onResult: (Any?) -> Unit = {}) {
        val activeClient = client
        if (activeClient == null) {
            _authState.value = TdAuthState.Error("TDLib ещё не инициализирована; запрос $name не отправлен.")
            return
        }
        try {
            val function = newApi(name, fields)
            val handlerClass = Class.forName("org.drinkless.tdlib.Client\$ResultHandler")
            val handler = callback(handlerClass) { result ->
                if (result?.javaClass?.simpleName == "Error") {
                    val code = runCatching { result.javaClass.getField("code").getInt(result) }.getOrDefault(0)
                    val message = runCatching { result.javaClass.getField("message").get(result) as? String }.getOrNull()
                        ?: "Неизвестная ошибка Telegram"
                    if (onError != null) onError(message) else _error.value = humanError(message, code)
                } else {
                    onResult(result)
                }
            }
            val method = activeClient.javaClass.methods.first { it.name == "send" && it.parameterCount == 2 }
            method.invoke(activeClient, function, handler)
        } catch (error: Throwable) {
            _error.value = (
                "TDLib $name: ${error.cause?.message ?: error.message ?: error.javaClass.simpleName}"
            )
        }
    }

    private fun callback(type: Class<*>, action: (Any?) -> Unit): Any =
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { proxy, method, args ->
            when (method.name) {
                "onResult" -> { action(args?.firstOrNull()); null }
                "onException" -> { action(args?.firstOrNull()); null }
                "toString" -> "WinkgramTdLibCallback"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.firstOrNull()
                else -> null
            }
        }
}

private class DatabaseKeyStore(private val context: Context) {
    private val alias = "winkgram.tdlib.database-key"
    private val preferences = context.getSharedPreferences("tdlib-key", Context.MODE_PRIVATE)

    fun getOrCreate(): ByteArray {
        val encoded = preferences.getString("wrapped", null)
        if (encoded != null) return decrypt(Base64.decode(encoded, Base64.NO_WRAP))
        val raw = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(raw)
        val wrapped = cipher.iv + encrypted
        check(preferences.edit().putString("wrapped", Base64.encodeToString(wrapped, Base64.NO_WRAP)).commit()) {
            "Could not persist TDLib database key"
        }
        return raw
    }

    private fun decrypt(wrapped: ByteArray): ByteArray {
        require(wrapped.size > 12) { "Stored TDLib key is invalid; refusing to overwrite the encrypted database." }
        val iv = wrapped.copyOfRange(0, 12)
        val ciphertext = wrapped.copyOfRange(12, wrapped.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun key(): java.security.Key {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.getKey(alias, null)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
