package run.freefall

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ModelClient(private val apiKey: String, private val model: String) {
    private val http = OkHttpClient.Builder()
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val system = """
        You control an Android phone. Reply with one command per line, nothing else.
        Commands: click X Y | double X Y | drag X1 Y1 X2 Y2 | scroll X Y DX DY |
        type "text" | press back|home|recents | open "App name" | wait MS |
        say "short reply" | done "summary".
        Coordinates are pixels of the screenshot you are given.
    """.trimIndent()

    fun plan(task: String, jpegBase64: String, uiText: String): List<String> {
        val parts = JSONArray()
            .put(JSONObject().put("inline_data", JSONObject()
                .put("mime_type", "image/jpeg")
                .put("data", jpegBase64)))
            .put(JSONObject().put("text", "Task: $task\n\nScreen text:\n$uiText"))

        val body = JSONObject()
            .put("systemInstruction", JSONObject()
                .put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", JSONArray().put(
                JSONObject().put("role", "user").put("parts", parts)))

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .header("x-goog-api-key", apiKey)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        http.newCall(req).execute().use { res ->
            val text = res.body?.string().orEmpty()
            if (!res.isSuccessful) error("Model error ${res.code}")
            val out = JSONObject(text).getJSONArray("candidates")
                .getJSONObject(0).getJSONObject("content")
                .getJSONArray("parts").getJSONObject(0).getString("text")
            return out.lines().filter { it.isNotBlank() }
        }
    }
}
