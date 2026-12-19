package run.freefall

enum class Verdict { ALLOW, ASK, BLOCK }

object SafetyGate {
    private val risky = listOf(
        "send", "delete", "remove", "pay", "buy", "purchase",
        "order", "transfer", "confirm", "submit", "sign out"
    )

    fun check(cmd: Command, screenText: String, onPasswordField: Boolean): Verdict {
        if (onPasswordField && cmd is Command.Type) return Verdict.ASK
        return when (cmd) {
            is Command.Unknown -> Verdict.BLOCK
            is Command.Click -> {
                val near = screenText.lowercase()
                if (risky.any { it in near }) Verdict.ASK else Verdict.ALLOW
            }
            is Command.Type -> if (cmd.text.length > 500) Verdict.ASK else Verdict.ALLOW
            else -> Verdict.ALLOW
        }
    }
}
