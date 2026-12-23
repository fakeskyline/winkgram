package app.winkgram.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.activity.compose.BackHandler
import app.winkgram.data.tdlib.*
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import app.winkgram.data.tdlib.TdAuthState
import app.winkgram.data.tdlib.TdChat
import app.winkgram.data.tdlib.TdLibClient
import app.winkgram.data.tdlib.TdLibConfig
import app.winkgram.ui.theme.WinkgramPreferences
import app.winkgram.data.tdlib.TdMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WinkgramApp() {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme,
        typography = MaterialTheme.typography,
        shapes = androidx.compose.material3.Shapes(medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(36.dp))
    ) { androidx.compose.material3.Surface(Modifier.fillMaxSize()) { AppContent() } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppContent() {
    val context = LocalContext.current
    val config = remember { TdLibConfig.fromBuildConfig() }
    val td = remember { TdLibClient.getInstance(context, config) }
    val auth by td.authState.collectAsState()
    val chats by td.chats.collectAsState()
    var selectedChatId by remember { mutableStateOf<Long?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }

    var profile by remember { mutableStateOf<String?>(null) }
    val error by td.error.collectAsState()
    LaunchedEffect(td) { td.start() }
    error?.let { text ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = td::clearError,
            confirmButton = { androidx.compose.material3.TextButton(td::clearError) { Text("Понятно") } },
            text = { Text(text) }
        )
    }

    if (auth !is TdAuthState.Ready) {
        AuthenticationScreen(auth = auth, onPhone = td::submitPhoneNumber, onCode = td::submitCode, onPassword = td::submitPassword)
        return
    }

    BackHandler(enabled = profile != null || selectedChatId != null) {
        if (profile != null) profile = null else selectedChatId = null
    }
    profile?.let { key -> ProfileScreen(td, key) { profile = null }; return }

    AnimatedContent(
        targetState = selectedChatId,
        transitionSpec = {
            val dir = if (targetState != null) 1 else -1
            (slideInHorizontally(spring(0.8f, 380f)) { it * dir / 3 } + fadeIn()) togetherWith fadeOut()
        },
        label = "screen"
    ) { id ->
        val open = chats.firstOrNull { it.id == id }
        if (open != null) ChatScreen(td, open, { selectedChatId = null }, { profile = it })
        else HomeScreen(td, chats, config, selectedTab, { selectedTab = it }, { selectedChatId = it }, { profile = "me" })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(td: TdLibClient, chats: List<TdChat>, config: TdLibConfig, selectedTab: Int, onTab: (Int) -> Unit, onOpen: (Long) -> Unit, onMe: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (selectedTab) {
                            0 -> "Winkgram"
                            else -> "Настройки"
                        },
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = { IconButton(onMe) { Icon(Icons.Rounded.Person, "Мой профиль") } }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { onTab(0) },
                    icon = { Icon(Icons.Rounded.ChatBubble, null) },
                    label = { Text("Чаты") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { onTab(1) },
                    icon = { Icon(Icons.Rounded.Settings, null) },
                    label = { Text("Настройки") }
                )
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> ChatsHome(td, chats, padding, onOpen = onOpen, onRefresh = { chats.forEach { td.loadHistory(it.id, 1) } })
            else -> SettingsHome(padding, config.isConfigured)
        }
    }
}

@Composable
private fun AuthenticationScreen(
    auth: TdAuthState,
    onPhone: (String) -> Unit,
    onCode: (String) -> Unit,
    onPassword: (String) -> Unit
) {
    var value by remember(auth) { mutableStateOf("") }
    var sent by remember(auth) { mutableStateOf(false) }
    val title = when (auth) {
        TdAuthState.Initializing -> "Подключение к Telegram"
        TdAuthState.WaitPhoneNumber -> "Номер телефона"
        TdAuthState.WaitCode -> "Код подтверждения"
        TdAuthState.WaitPassword -> "Облачный пароль"
        TdAuthState.Ready -> "Готово"
        is TdAuthState.Error -> "Не удалось подключиться"
    }
    val context = LocalContext.current
    val failure by remember { TdLibClient.getInstance(context, TdLibConfig.fromBuildConfig()).error }.collectAsState()
    LaunchedEffect(failure) { if (failure != null) sent = false }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 26.dp).animateContentSize(spring(0.7f, 300f)),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Icon(Icons.Rounded.ChatBubble, null, Modifier.padding(22.dp).size(42.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(22.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        when (auth) {
            TdAuthState.Initializing -> Text("Инициализация официальной TDLib…")
            TdAuthState.WaitPhoneNumber -> {
                Text("Введи номер телефона в международном формате.")
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(value, { value = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Номер телефона") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone), singleLine = true)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { sent = true; onPhone(value) }, enabled = value.isNotBlank() && !sent, modifier = Modifier.fillMaxWidth()) { Text("Продолжить") }
            }
            TdAuthState.WaitCode -> {
                Text("Введи код, полученный в Telegram или SMS.")
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(value, { value = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Код") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number), singleLine = true)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { sent = true; onCode(value) }, enabled = value.isNotBlank() && !sent, modifier = Modifier.fillMaxWidth()) { Text("Подтвердить") }
            }
            TdAuthState.WaitPassword -> {
                Text("Для аккаунта включена двухэтапная аутентификация.")
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(value, { value = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Пароль") }, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), singleLine = true)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { sent = true; onPassword(value) }, enabled = value.isNotBlank() && !sent, modifier = Modifier.fillMaxWidth()) { Text("Войти") }
            }
            is TdAuthState.Error -> {
                Text(auth.message, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(12.dp))
                Text("Вернись назад и проверь номер или подключение к сети.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TdAuthState.Ready -> Unit
        }
    }
}

@Composable
private fun ChatsHome(
    td: TdLibClient,
    chats: List<TdChat>,
    padding: PaddingValues,
    onOpen: (Long) -> Unit,
    onRefresh: () -> Unit
) {
    if (chats.isEmpty()) {
        Column(
            Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.ChatBubble, null, Modifier.size(52.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(14.dp))
            Text("Загрузка переписок", fontWeight = FontWeight.SemiBold)
            Text("Winkgram получает список чатов из Telegram.")
            Spacer(Modifier.height(16.dp))
            Button(onClick = onRefresh) { Text("Обновить") }
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        items(chats, key = { it.id }) { chat ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onOpen(chat.id) }.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val peers by td.peers.collectAsState()
                LaunchedEffect(chat.id) { td.loadPeer("c${chat.id}") }
                Avatar(td, chat.title, peers["c${chat.id}"]?.photoId)
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(chat.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Spacer(Modifier.height(3.dp))
                    Text(chat.lastMessage.ifBlank { "Нет сообщений" }, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (chat.lastMessageDate > 0) {
                        Text(formatTime(chat.lastMessageDate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (chat.unreadCount > 0) {
                        Spacer(Modifier.height(5.dp))
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                            Text(chat.unreadCount.toString(), modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatScreen(td: TdLibClient, chat: TdChat, onBack: () -> Unit, onProfile: (String) -> Unit) {
    val peers by td.peers.collectAsState()
    var blocked by remember(chat.id) { mutableStateOf<String?>("Проверяем права…") }
    LaunchedEffect(chat.id) { td.loadPeer("c${chat.id}"); td.checkCanWrite(chat.id) { blocked = it } }
    val allMessages by td.messages.collectAsState()
    val messages = allMessages[chat.id].orEmpty()
    var draft by remember(chat.id) { mutableStateOf("") }

    LaunchedEffect(chat.id) { td.loadHistory(chat.id) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Row(Modifier.clickable { onProfile("c${chat.id}") }, verticalAlignment = Alignment.CenterVertically) { Avatar(td, chat.title, peers["c${chat.id}"]?.photoId, 40); Column(Modifier.padding(start = 10.dp)) { Text(chat.title, fontWeight = FontWeight.SemiBold); Text("Профиль", style = MaterialTheme.typography.labelSmall) } } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Назад") } }
            )
        },
        bottomBar = {
            if (blocked != null) Text(blocked!!, Modifier.fillMaxWidth().padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            else Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Сообщение") },
                    shape = RoundedCornerShape(26.dp),
                    maxLines = 5
                )
                IconButton(
                    onClick = {
                        td.sendText(chat.id, draft)
                        draft = ""
                    },
                    enabled = draft.isNotBlank()
                ) {
                    Icon(Icons.Rounded.Send, "Отправить", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    ) { padding ->
        if (messages.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Загрузка сообщений…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    val key = message.senderKey
                    LaunchedEffect(key) { if (key != null && key !in peers) td.loadPeer(key) }
                    Column {
                    val sender = key?.let { peers[it] }
                    if (!message.outgoing && sender != null) Row(Modifier.clickable { onProfile(key) }.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(td, sender.name, sender.photoId, 24)
                        Text(sender.name, Modifier.padding(start = 6.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().animateContentSize(),
                        horizontalArrangement = if (message.outgoing) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (message.outgoing) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(0.86f)
                        ) {
                            Column(Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                                message.media?.let { MediaView(td, it) }
                                if (message.text.isNotBlank()) Text(message.text)
                                else if (message.media == null) Text("Неподдерживаемый тип сообщения")
                                Text(formatTime(message.date), modifier = Modifier.align(Alignment.End), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileScreen(td: TdLibClient, key: String, onBack: () -> Unit) {
    val peers by td.peers.collectAsState()
    LaunchedEffect(key) { td.loadPeer(key) }
    Scaffold(topBar = { TopAppBar(title = { Text("Профиль") }, navigationIcon = { IconButton(onBack) { Icon(Icons.Rounded.ArrowBack, "Назад") } }) }) { padding ->
        val peer = peers[key]
        Column(Modifier.fillMaxSize().padding(padding).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (peer == null) androidx.compose.material3.CircularProgressIndicator() else {
                Avatar(td, peer.name, peer.photoId, 128)
                Text(peer.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                if (peer.info.isNotBlank()) Text(peer.info, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (peer.about.isNotBlank()) Card(Modifier.fillMaxWidth()) { Text(peer.about, Modifier.padding(20.dp)) }
            }
        }
    }
}

@Composable
private fun SettingsHome(padding: PaddingValues, configured: Boolean) {
    val theme by WinkgramPreferences.theme
    val accent by WinkgramPreferences.accent
    val scale by WinkgramPreferences.fontScale
    LazyColumn(
        Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Внешний вид", fontWeight = FontWeight.Bold) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Тема", fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "Системная", "light" to "Светлая", "dark" to "Тёмная").forEach { (key, label) ->
                        androidx.compose.material3.FilterChip(
                            selected = theme == key,
                            onClick = { WinkgramPreferences.setTheme(key) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Акцентный цвет", fontWeight = FontWeight.Medium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("blue" to "Синий", "purple" to "Фиолетовый", "green" to "Зелёный", "orange" to "Оранжевый").forEach { (key, label) ->
                        androidx.compose.material3.FilterChip(
                            selected = accent == key,
                            onClick = { WinkgramPreferences.setAccent(key) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
        item {
            Column {
                Text("Размер текста: ${(scale * 100).toInt()}%", fontWeight = FontWeight.Medium)
                androidx.compose.material3.Slider(
                    value = scale,
                    onValueChange = WinkgramPreferences::setFontScale,
                    valueRange = 0.8f..1.4f
                )
            }
        }
        item { Text("Подключение", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp)) }
        item { SettingRow("Telegram API", if (configured) "Настроен" else "Не настроен") }
        item { SettingRow("TDLib JNI", "Официальная библиотека") }
        item { Text("О приложении", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp)) }
        item { SettingRow("Winkgram", "0.1.0 · Android") }
        item { SettingRow("Данные", "Локальная база TDLib зашифрована") }
    }
}

@Composable
private fun SettingRow(title: String, value: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(value, color = MaterialTheme.colorScheme.secondary)
        }
    }
}

private fun formatTime(epochSeconds: Int): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochSeconds.toLong() * 1000L))
