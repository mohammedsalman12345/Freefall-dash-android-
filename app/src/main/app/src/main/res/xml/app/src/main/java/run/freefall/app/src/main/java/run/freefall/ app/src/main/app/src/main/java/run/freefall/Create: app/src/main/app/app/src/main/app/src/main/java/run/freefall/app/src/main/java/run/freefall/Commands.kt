
package run.freefall

sealed class Command {
    data class Click(val x: Int, val y: Int, val times: Int = 1) : Command()
    data class Drag(val x1: Int, val y1: Int, val x2: Int, val y2: Int) : Command()
    data class Scroll(val x: Int, val y: Int, val dx: Int, val dy: Int) : Command()
    data class Type(val text: String) : Command()
    data class Press(val key: String) : Command()
    data class Open(val target: String) : Command()
    data class Wait(val ms: Long) : Command()
    data class Say(val text: String) : Command()
    data class Done(val summary: String) : Command()
    data class Unknown(val line: String) : Command()
}

object Commands {

    private val quoted = Regex("\"(.*)\"")

    fun parse(line: String): Command {
        val s = line.trim()
        if (s.isEmpty()) return Command.Unknown(s)

        val p = s.split(Regex("\\s+"))
        val q = quoted.find(s)?.groupValues?.get(1) ?: ""

        return try {
            when (p[0].lowercase()) {
                "click" -> Command.Click(p[1].toInt(), p[2].toInt())
                "double" -> Command.Click(p[1].toInt(), p[2].toInt(), 2)
                "drag" -> Command.Drag(
                    p[1].toInt(), p[2].toInt(),
                    p[3].toInt(), p[4].toInt()
                )
                "scroll" -> Command.Scroll(
                    p[1].toInt(), p[2].toInt(),
                    p[3].toInt(), p[4].toInt()
                )
                "type" -> Command.Type(q)
                "press" -> Command.Press(p[1].lowercase())
                "open" -> Command.Open(q)
                "wait" -> Command.Wait(
                    p[1].toLong().coerceIn(0, 5000)
                )
                "say" -> Command.Say(q)
                "done" -> Command.Done(q)
                else -> Command.Unknown(s)
            }
        } catch (e: Exception) {
            Command.Unknown(s)
        }
    }
}
