package app.winkgram.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Material3ExpressiveApi
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.winkgram.data.tdlib.TdLibConfig
import app.winkgram.data.tdlib.TdLibRuntime

@OptIn(ExperimentalMaterial3Api::class, Material3ExpressiveApi::class)
@Composable
fun WinkgramApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    val runtime = remember { TdLibRuntime.inspect() }
    val config = remember { TdLibConfig.fromBuildConfig() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (selectedTab == 0) "Winkgram" else if (selectedTab == 1) "Архив" else "Настройки", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors()
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 }, icon = { Icon(Icons.Rounded.ChatBubble, null) }, label = { Text("Чаты") })
                NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 }, icon = { Icon(Icons.Rounded.Archive, null) }, label = { Text("Архив") })
                NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 }, icon = { Icon(Icons.Rounded.Settings, null) }, label = { Text("Настройки") })
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> ChatsHome(padding, runtime.available, runtime.detail, config.isConfigured)
            1 -> EmptySection(padding, "Архив пока пуст")
            else -> SettingsHome(padding, config.isConfigured, runtime.available)
        }
    }
}

@Composable
private fun ChatsHome(padding: PaddingValues, tdlibAvailable: Boolean, detail: String, configured: Boolean) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (tdlibAvailable && configured) "TDLib готова" else "Требуется настройка TDLib", fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            !configured -> "Добавь TELEGRAM_API_ID и TELEGRAM_API_HASH в конфигурацию сборки."
                            !tdlibAvailable -> detail
                            else -> "Нативная библиотека найдена. Следующий шаг — подключение авторизации и синхронизации."
                        }
                    )
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.ChatBubble, null, Modifier.size(54.dp), tint = androidx.compose.material3.MaterialTheme.colorScheme.primary)
                Text("Переписки появятся здесь", fontWeight = FontWeight.SemiBold)
                Text("Winkgram пока не подключён к аккаунту Telegram.")
            }
        }
    }
}

@Composable
private fun EmptySection(padding: PaddingValues, title: String) {
    Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(title)
    }
}

@Composable
private fun SettingsHome(padding: PaddingValues, configured: Boolean, tdlibAvailable: Boolean) {
    LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Внешний вид", fontWeight = FontWeight.Bold) }
        item { SettingRow("Тема", "Системная") }
        item { SettingRow("Акцент", "Legacy · Telegram Blue") }
        item { SettingRow("Размер текста", "По умолчанию") }
        item { Text("Подключение", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp)) }
        item { SettingRow("Telegram API", if (configured) "Настроен" else "Не настроен") }
        item { SettingRow("TDLib JNI", if (tdlibAvailable) "Загружена" else "Не найдена") }
        item { Text("О приложении", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp)) }
        item { SettingRow("Winkgram", "0.1.0 · Android") }
        item { SettingRow("Данные", "Хранятся локально на устройстве") }
    }
}

@Composable
private fun SettingRow(title: String, value: String) {
    Card {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(value, color = androidx.compose.material3.MaterialTheme.colorScheme.secondary)
        }
    }
}
