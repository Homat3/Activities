package team.notefold

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import team.notefold.ui.NoteFold

class MainActivity:ComponentActivity() {
    private val model by viewModels<NoteModel>()
    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { NoteFold(model) }
        if(savedInstanceState==null)model.incoming(intent)
    }
    override fun onNewIntent(intent:Intent) {
        super.onNewIntent(intent)
        // Consume once. Keep the original launch intent so recreation cannot replay incoming content.
        model.incoming(intent)
    }
    override fun onResume(){
        super.onResume()
        model.refreshReminders()
    }
}
