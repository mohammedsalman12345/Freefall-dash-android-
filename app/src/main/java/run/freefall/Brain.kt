package run.freefall

import kotlinx.coroutines.*

class Brain(
    private val client: ModelClient,
    private val ask: suspend (String) -> Boolean,
    private val log: (String) -> Unit
) {
    @Volatile var stopped = false

    suspend fun run(task: String) = withContext(Dispatchers.IO) {
        stopped = false
        val svc = ActionService.instance
            ?: return@withContext log("Turn on the Freefall accessibility service first.")
        withContext(Dispatchers.Main) { Overlay.show { stopped = true } }
        try {
            repeat(12) {
                if (stopped) return@withContext log("Stopped.")
                val frame = svc.frame() ?: return@withContext log("Could not read the screen.")
                val lines = try {
                    client.plan(task, frame, svc.screenText())
                } catch (e: Exception) {
                    return@withContext log(e.message ?: "Model error")
                }

                for (line in lines) {
                    if (stopped) return@withContext log("Stopped.")
                    val cmd = Commands.parse(line)
                    if (cmd is Command.Done) return@withContext log(cmd.summary)
                    if (cmd is Command.Say) { log(cmd.text); continue }
                    val near = if (cmd is Command.Click) svc.textAt(cmd.x, cmd.y) else ""
                    when (SafetyGate.check(cmd, near, svc.focusedIsPassword())) {
                        Verdict.BLOCK -> { log("Skipped: $line"); continue }
                        Verdict.ASK -> if (!ask(line)) return@withContext log("You said no. Stopped.")
                        Verdict.ALLOW -> {}
                    }
                    svc.run(cmd)
                    delay(400)
                }
            }
            log("Reached the step limit.")
        } finally {
            withContext(Dispatchers.Main) { Overlay.hide() }
        }
    }
}
