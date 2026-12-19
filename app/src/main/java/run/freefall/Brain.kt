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
        if (svc == null) {
            log("Turn on the Freefall accessibility service first.")
            return@withContext
        }
        repeat(12) {
            if (stopped) { log("Stopped."); return@withContext }
            val frame = svc.frame()
            if (frame == null) { log("Could not read the screen."); return@withContext }
            val lines = try {
                client.plan(task, frame, svc.screenText())
            } catch (e: Exception) {
                log(e.message ?: "Model error")
                return@withContext
            }

            for (line in lines) {
                if (stopped) { log("Stopped."); return@withContext }
                val cmd = Commands.parse(line)
                if (cmd is Command.Done) { log(cmd.summary); return@withContext }
                if (cmd is Command.Say) { log(cmd.text); continue }
                val near = if (cmd is Command.Click) svc.textAt(cmd.x, cmd.y) else ""
                when (SafetyGate.check(cmd, near, svc.focusedIsPassword())) {
                    Verdict.BLOCK -> { log("Skipped: $line"); continue }
                    Verdict.ASK -> if (!ask(line)) {
                        log("You said no. Stopped.")
                        return@withContext
                    }
                    Verdict.ALLOW -> {}
                }
                svc.run(cmd)
                delay(400)
            }
        }
        log("Reached the step limit.")
    }
}
