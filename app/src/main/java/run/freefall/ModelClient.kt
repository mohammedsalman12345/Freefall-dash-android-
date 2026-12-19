
package run.freefall

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ModelClient(
    private val apiKey: String,
    private val model: String
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val system = """
        You are an assistant planning safe actions on an Android screen.
        Reply with one command per line and nothing else.

        Commands:
        click X Y
        double X Y
        drag X1 Y1 X2 Y2
        scroll X Y DX DY
        type "text"
        press back|home|recents
        open "App name"
        wait MS
        say "short reply"
        done "summary"

        Coordinates are pixels of the screenshot.
        Never invent screen details.
        Do not perform payments, purchases, sending,
        deleting, or account changes.
        Stop and explain if an action needs sensitive
        information or could have serious consequences.
    """.trimIndent()

    fun plan(
        task: String,
        jpegBase64: String,
        uiText: String
    ): List<String> {

        require(apiKey.isNotBlank()) { "API key is missing." }
        require(model.isNotBlank()) { "Model name is missing." }

        val content = JSONArray()
            .put(
                JSONObject()
                    .put("type", "image")
                    .put(
                        "source",
                        JSONObject()
                            .put("type", "base64")
                            .put("media_type", "image/jpeg")
                            .put("data", jpegBase64)
                    )
            )
            .put(
                JSONObject()
                    .put("type", "text")
                    .put(
                        "text",
                        "Task: $task\n\nScreen text:\n$uiText"
                    )
            )

        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", 400)
            .put("system", system)
            .put(
                "messages",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", content)
                )
            )

        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .post(
                body.toString().toRequestBody(
                    "application/json".toMediaType()
                )
            )
            .build()

        http.newCall(request).execute().use { response ->

            val responseText = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                throw IllegalStateException(
                    "Model error: HTTP ${response.code}"
                )
            }

            val json = JSONObject(responseText)
            val blocks = json.getJSONArray("content")

            val answer = buildString {
                for (i in 0 until blocks.length()) {
                    val block = blocks.getJSONObject(i)
                    if (block.optString("type") == "text") {
                        append(block.optString("text"))
                        append("\n")
                    }
                }
            }

            return answer.lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
        }
    }
}
