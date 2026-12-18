package run.freefall

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    private val scope = MainScope()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val mk = MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        val prefs = EncryptedSharedPreferences.create(
            this, "freefall", mk,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        setContent { MaterialTheme { Screen(prefs) } }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    @Composable
    fun Screen(prefs: android.content.SharedPreferences) {
        var key by remember { mutableStateOf(prefs.getString("key", "") ?: "") }
        var model by remember { mutableStateOf(prefs.getString("model", "") ?: "") }
        var task by remember { mutableStateOf("") }
        var log by remember { mutableStateOf("") }
        var pending by remember { mutableStateOf<Pair<String, CompletableDeferred<Boolean>>?>(null) }
        var brain by remember { mutableStateOf<Brain?>(null) }

        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Freefall", style = MaterialTheme.typography.headlineSmall)
            Button(onClick = {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }) { Text("Turn on accessibility service") }

            OutlinedTextField(key, { key = it }, label = { Text("API key") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(model, { model = it }, label = { Text("Model name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(task, { task = it }, label = { Text("What should I do?") }, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    prefs.edit().putString("key", key).putString("model", model).apply()
                    val b = Brain(ModelClient(key, model), { line ->
                        val d = CompletableDeferred<Boolean>()
                        pending = line to d
                        d.await().also { pending = null }
                    }, { msg -> log = msg + "\n" + log })
                    brain = b
                    scope.launch { b.run(task) }
                }) { Text("Run") }
                OutlinedButton(onClick = { brain?.stopped = true }) { Text("Stop") }
            }

            pending?.let { (line, d) ->
                Card {
                    Column(Modifier.padding(12.dp)) {
                        Text("Allow this step? $line")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { d.complete(true) }) { Text("Allow") }
                            OutlinedButton(onClick = { d.complete(false) }) { Text("Cancel") }
                        }
                    }
                }
            }
            Text(log)
        }
    }
}
