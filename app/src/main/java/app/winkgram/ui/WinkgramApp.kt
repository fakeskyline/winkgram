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
import androidx.compose.material.icons.rounded.Archive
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
import app.winkgram.data.tdlib.TdLibConfig\nimport app.winkgram.ui.theme.WinkgramPreferences
import app.winkgram.data.tdlib.TdMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WinkgramApp() {
    val context = LocalContext.current
    val config = remember { TdLibConfig.fromBuildConfig() }
    val td = remember { TdLibClient.getInstance(context, config) }
    val auth by td.authState.collectAsState()
    val chats by td.chats.collectAsState()
    var selectedChatId by remember { mutableStateOf<Long?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(td) { td.start() }

    if (auth !is TdAuthState.Ready) {
        AuthenticationScreen(auth = auth, onPhone = td::submitPhoneNumber, onCode = td::submitCode, onPassword = td::submitPassword)
        return
    }

    val selectedChat = chats.firstOrNull { it.id == selectedChatId }
    if (selectedChat != null) {
        ChatScreen(
            td = td,
            chat = selectedChat,
            onBack = { selectedChatId = null }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (selectedTab) {
                            0 -> "Winkgram"
                            1 -> "Архив"
                            else -> "Настройки"
                        },
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors()
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.ChatBubble, null) },
                    label = { Text("Чаты") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Archive, null) },
                    label = { Text("Архив") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Settings, null) },
                    label = { Text("Настройки") }
                )
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> ChatsHome(chats, padding, onOpen = { selectedChatId = it }, onRefresh = { chats.forEach { chat -> td.loadHistory(chat.id, 1) } })
            1 -> EmptySection(padding, "Архив Telegram")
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
    val title = when (auth) {
        TdAuthState.Initializing -> "Подключение к Telegram"
        TdAuthState.WaitPhoneNumber -> "Номер телефона"
        TdAuthState.WaitCode -> "Код подтверждения"
        TdAuthState.WaitPassword -> "Облачный пароль"
        TdAuthState.Ready -> "Готово"
        is TdAuthState.Error -> "Не удалось подключиться"
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 26.dp),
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
                OutlinedTextField(value, { value = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Номер телефона") }, singleLine = true)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { onPhone(value) }, modifier = Modifier.fillMaxWidth()) { Text("Продолжить") }
            }
            TdAuthState.WaitCode -> {
                Text("Введи код, полученный в Telegram или SMS.")
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(value, { value = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Код") }, singleLine = true)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { onCode(value) }, modifier = Modifier.fillMaxWidth()) { Text("Подтвердить") }
            }
            TdAuthState.WaitPassword -> {
                Text("Для аккаунта включена двухэтапная аутентификация.")
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(value, { value = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Пароль") }, singleLine = true)
                Spacer(Modifier.height(12.dp))
                Button(onClick = { onPassword(value) }, modifier = Modifier.fillMaxWidth()) { Text("Войти") }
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
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(52.dp)) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(chat.title.firstOrNull()?.uppercase() ?: "?", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatScreen(td: TdLibClient, chat: TdChat, onBack: () -> Unit) {
    val allMessages by td.messages.collectAsState()
    val messages = allMessages[chat.id].orEmpty()
    var draft by remember(chat.id) { mutableStateOf("") }

    LaunchedEffect(chat.id) { td.loadHistory(chat.id) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column { Text(chat.title, fontWeight = FontWeight.SemiBold); Text("Telegram", style = MaterialTheme.typography.labelSmall) } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Назад") } }
            )
        },
        bottomBar = {
            Row(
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (message.outgoing) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (message.outgoing) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(0.86f)
                        ) {
                            Column(Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                                Text(message.text.ifBlank { "Медиа или неподдерживаемый тип сообщения" })
                                Text(formatTime(message.date), modifier = Modifier.align(Alignment.End), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptySection(padding: PaddingValues, title: String) {
    Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
        Text(title)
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
