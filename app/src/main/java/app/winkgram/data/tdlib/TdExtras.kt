package app.winkgram.data.tdlib

import org.drinkless.tdlib.TdApi

/** Модель приложения (не класс TDLib). */
enum class MediaKind { PHOTO, VIDEO, AUDIO, FILE }
data class TdMedia(val kind: MediaKind, val fileId: Int, val size: Long, val name: String = "", val thumbId: Int? = null)

data class Peer(val name: String, val photoId: Int? = null, val about: String = "", val info: String = "")

internal fun Any.obj(name: String): Any? = runCatching { javaClass.getField(name).get(this) }.getOrNull()
private fun Any.type() = javaClass.simpleName
private fun Any.fileId() = obj("id") as? Int

internal fun humanError(raw: String?, code: Int = 0): String {
    val m = raw.orEmpty()
    return when {
        "PHONE_NUMBER_INVALID" in m -> "Неверный номер телефона"
        "PHONE_CODE" in m -> "Неверный или просроченный код"
        "PASSWORD_HASH_INVALID" in m -> "Неверный пароль"
        code == 429 || "FLOOD" in m || "Too Many" in m -> "Слишком много попыток, подождите ($m)"
        "ADMIN" in m || "WRITE_FORBIDDEN" in m || "write access" in m -> "Нет прав писать в этот чат"
        "PREMIUM" in m -> "Нужен Telegram Premium"
        "STAR" in m || "PAID" in m || "PAYMENT" in m -> "Отправка сообщений здесь платная (Stars)"
        else -> "Ошибка Telegram: $m"
    }
}

internal fun senderKey(sender: Any?): String? = when (sender?.type()) {
    "MessageSenderUser" -> "u${sender.obj("userId")}"
    "MessageSenderChat" -> "c${sender.obj("chatId")}"
    else -> null
}

internal fun media(message: Any): TdMedia? {
    return when (val c = (message as? TdApi.Message)?.content) {
        is TdApi.MessagePhoto -> c.photo.sizes
            .maxByOrNull { it.width.toLong() * it.height }
            ?.let { toMedia(MediaKind.PHOTO, it.photo) }
        is TdApi.MessageVideo -> toMedia(MediaKind.VIDEO, c.video.video, c.video.fileName, c.video.thumbnail?.file)
        is TdApi.MessageAnimation -> toMedia(MediaKind.VIDEO, c.animation.animation, c.animation.fileName, c.animation.thumbnail?.file)
        is TdApi.MessageVideoNote -> toMedia(MediaKind.VIDEO, c.videoNote.video, thumb = c.videoNote.thumbnail?.file)
        is TdApi.MessageDocument -> toMedia(MediaKind.FILE, c.document.document, c.document.fileName, c.document.thumbnail?.file)
        is TdApi.MessageVoiceNote -> toMedia(MediaKind.AUDIO, c.voiceNote.voice)
        is TdApi.MessageAudio -> toMedia(MediaKind.AUDIO, c.audio.audio, c.audio.fileName)
        else -> null
    }
}

private fun toMedia(kind: MediaKind, file: TdApi.File, name: String = "", thumb: TdApi.File? = null) =
    TdMedia(kind, file.id, if (file.size > 0) file.size else file.expectedSize, name, thumb?.id)

fun TdLibClient.download(fileId: Int, onDone: (String?) -> Unit) = send(
    "DownloadFile",
    mapOf("fileId" to fileId, "priority" to 16, "offset" to 0L, "limit" to 0L, "synchronous" to true),
    onError = { onDone(null) }
) { onDone(it?.obj("local")?.obj("path") as? String) }

/** key: "c<chatId>", "u<userId>" or "me". */
fun TdLibClient.loadPeer(key: String) {
    fun put(p: Peer) { _peers.value = _peers.value + (key to p) }
    fun user(u: Any) {
        val id = u.obj("id") as Long
        val name = "${u.obj("firstName")} ${u.obj("lastName") ?: ""}".trim()
        val nick = (u.obj("usernames")?.obj("activeUsernames") as? Array<*>)?.firstOrNull()?.let { "@$it" }
        val phone = (u.obj("phoneNumber") as? String)?.takeIf { it.isNotBlank() }?.let { "+$it" }
        val premium = if (u.obj("isPremium") == true) "Premium" else null
        val base = Peer(name, u.obj("profilePhoto")?.obj("small")?.fileId(), info = listOfNotNull(nick, phone, premium).joinToString(" · "))
        put(base)
        send("GetUserFullInfo", mapOf("userId" to id), onError = {}) { put(base.copy(about = it?.obj("bio")?.obj("text") as? String ?: "")) }
    }
    if (key == "me") return send("GetMe") { it?.let(::user) }
    val id = key.drop(1).toLong()
    if (key[0] == 'u') return send("GetUser", mapOf("userId" to id), onError = {}) { it?.let(::user) }
    send("GetChat", mapOf("chatId" to id), onError = {}) { chat ->
        val type = chat?.obj("type") ?: return@send
        if (type.type() == "ChatTypePrivate") {
            send("GetUser", mapOf("userId" to type.obj("userId"))) { it?.let(::user) }
        } else {
            val base = Peer(chat.obj("title") as? String ?: "Чат", chat.obj("photo")?.obj("small")?.fileId())
            put(base)
            val group = type.obj("supergroupId")
            val request = if (group != null) "GetSupergroupFullInfo" else "GetBasicGroupFullInfo"
            val args = if (group != null) mapOf("supergroupId" to group) else mapOf("basicGroupId" to type.obj("basicGroupId"))
            send(request, args, onError = {}) { full ->
                val count = (full?.obj("memberCount") as? Int)?.takeIf { it > 0 }?.let { "Участников: $it" }.orEmpty()
                put(base.copy(about = full?.obj("description") as? String ?: "", info = count))
            }
        }
    }
}

/** Reports null if the user may write, otherwise the reason. */
fun TdLibClient.checkCanWrite(chatId: Long, onResult: (String?) -> Unit) = send("GetChat", mapOf("chatId" to chatId)) { chat ->
    val type = chat?.obj("type") ?: return@send
    val muted = if (chat.obj("permissions")?.obj("canSendBasicMessages") == false) "В этом чате писать могут только администраторы" else null
    when (type.type()) {
        "ChatTypePrivate" -> send("CanSendMessageToUser", mapOf("userId" to type.obj("userId"), "onlyLocal" to false), onError = { onResult(null) }) {
            val result = it?.type().orEmpty()
            onResult(when {
                "RestrictsNewChats" in result -> "Написать первым можно только с Telegram Premium"
                "PaidMessages" in result -> "Сообщения платные: ${it?.obj("outgoingPaidMessageStarCount")} ⭐. Оплата пока не поддерживается"
                "Deleted" in result -> "Аккаунт удалён"
                else -> null
            })
        }
        "ChatTypeSupergroup", "ChatTypeBasicGroup" -> {
            val superId = type.obj("supergroupId")
            val args = if (superId != null) mapOf("supergroupId" to superId) else mapOf("basicGroupId" to type.obj("basicGroupId"))
            send(if (superId != null) "GetSupergroup" else "GetBasicGroup", args) { g ->
                val status = g?.obj("status")
                val admin = status?.type() == "ChatMemberStatusAdministrator"
                val owner = status?.type() == "ChatMemberStatusCreator"
                val stars = g?.obj("paidMessageStarCount") as? Long ?: 0L
                onResult(when {
                    owner -> null
                    status?.type() == "ChatMemberStatusBanned" -> "Вы заблокированы в этом чате"
                    g?.obj("isChannel") == true -> if (admin && status?.obj("rights")?.obj("canPostMessages") == true) null else "Публиковать в канале могут только администраторы с правом постинга"
                    status?.type() == "ChatMemberStatusLeft" -> "Вы не участник этого чата"
                    admin -> null
                    status?.type() == "ChatMemberStatusRestricted" && status.obj("permissions")?.obj("canSendBasicMessages") == false -> "Вам ограничили отправку сообщений"
                    stars > 0 -> "Сообщения платные: $stars ⭐. Оплата пока не поддерживается"
                    else -> muted
                })
            }
        }
        else -> onResult(muted)
    }
}
