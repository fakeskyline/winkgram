package app.winkgram

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.winkgram.ui.WinkgramApp
import app.winkgram.ui.theme.WinkgramTheme\nimport app.winkgram.ui.theme.WinkgramPreferences

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WinkgramPreferences.initialize(this)\n        setContent {
            WinkgramTheme {
                Surface(modifier = Modifier.fillMaxSize()) { WinkgramApp() }
            }
        }
    }
}
