package app.mashhad.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.mashhad.player.ui.MashhadNav
import app.mashhad.player.ui.theme.MashhadTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MashhadTheme {
                MashhadNav()
            }
        }
    }
}
