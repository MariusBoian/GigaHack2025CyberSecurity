package md.evo.cyber.core.util

import org.json.JSONArray
import org.json.JSONObject

object JsonUtils {
    /** Pretty prints a JSONObject / JSONArray or a Kotlin Map/List structure. Returns null if unknown. */
    fun prettyJson(obj: Any?): String? = when (obj) {
        null -> null
        is JSONObject -> obj.toString(2)
        is JSONArray  -> obj.toString(2)
        is Map<*, *>  -> JSONObject(obj).toString(2)
        is List<*>    -> JSONArray(obj).toString(2)
        else -> null
    }
}
