// FOX --> Shizuku 13.1.5 made newProcess private; keep the command path until it is replaced with UserService.
package eu.kanade.tachiyomi.extension

import rikka.shizuku.Shizuku
import java.lang.reflect.Method

internal fun shizukuNewProcess(command: Array<String>): Process {
    val method: Method = Shizuku::class.java.getDeclaredMethod(
        "newProcess",
        Array<String>::class.java,
        Array<String>::class.java,
        String::class.java,
    )
    method.isAccessible = true
    return method.invoke(null, command, null, null) as Process
}
// FOX <--
