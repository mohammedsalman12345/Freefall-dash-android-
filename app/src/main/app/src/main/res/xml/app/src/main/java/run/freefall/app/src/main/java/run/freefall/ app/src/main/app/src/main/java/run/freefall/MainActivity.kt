
package run.freefall

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val masterKey = MasterKey.Builder(this)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        val prefs = EncryptedSharedPreferences.create(
            this,
            "freefall_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )

        setContent {
            MaterialTheme {
                FreefallScreen(prefs)
            }
        }
    }

    @Composable
    private fun FreefallScreen(
        prefs: android.content.SharedPreferences
    ) {
        var apiKey by remember {
            mutableStateOf(prefs.getString("api_key", "") ?: "")
        }

        var model by remember {
            mutableStateOf(
                prefs.getString("model", "claude-sonnet-4-20250514") ?: ""
            )
        }

        var task by remember {
            mutableStateOf("")
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            Text(
                text = "FREEFALL",
                style = MaterialTheme.typography.headlineLarge
            )

            Text(
                text = "Your Android AI Assistant",
                style = MaterialTheme.typography.bodyLarge
            )

            HorizontalDivider()

            Text("AI Configuration")

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("Anthropic API Key") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password
                ),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("Model name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Button(
                onClick = {
                    if (apiKey.isBlank() || model.isBlank()) {
                        Toast.makeText(
                            this@MainActivity,
                            "Enter the API key and model name",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        prefs.edit()
                            .putString("api_key", apiKey.trim())
                            .putString("model", model.trim())
                            .apply()

                        Toast.makeText(
                            this@MainActivity,
                            "Settings saved securely",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Settings")
            }

            HorizontalDivider()

            Text("Your Instructions")

            OutlinedTextField(
                value = task,
                onValueChange = { task = it },
                label = { Text("What should Freefall do?") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            Button(
                onClick = {
                    Toast.makeText(
                        this@MainActivity,
                        "Automation engine will be connected in the next stage.",
                        Toast.LENGTH_LONG
                    ).show()
                },
                enabled = task.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Run")
            }

            OutlinedButton(
                onClick = {
                    task = ""
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Clear")
            }

            HorizontalDivider()

            Text("System Status")

            Text("AI configuration: Not tested")
            Text("Accessibility: Not connected")
            Text("Voice control: Coming soon")
            Text("Automation engine: Under development")

            Text(
                text = "Freefall will ask for approval before sensitive actions.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
