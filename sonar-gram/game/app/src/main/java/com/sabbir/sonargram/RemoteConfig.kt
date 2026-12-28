package com.sabbir.sonargram

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/** Device settings snapshot, separate from the village save. */
class RemoteConfig private constructor(
    val configVersion: Int, val gameVersion: String, val messageBn: String, val messageEn: String,
    private val wages: List<Int>, val cropGrowMultiplier: Float, private val cropPriceMultiplier: Float,
    private val seedCostMultiplier: Float, val dailyRewardTokens: List<Int>,
    val questTokenReward: Int, val achievementTokenReward: Int, val festivalTokenReward: Int,
    val canalCostPerTile: Int, val bridgeCostTaka: Int, val bridgeCostWood: Int,
    private val groceryDailyIncome: List<Int>, val leaderboardUrl:String
) {
    fun wage(role: WorkerRole) = wages[role.ordinal]
    fun seedCost(base: Int) = (base*seedCostMultiplier).roundToInt().coerceAtLeast(1)
    fun cropPrice(base: Int) = (base*cropPriceMultiplier).roundToInt().coerceAtLeast(1)
    fun groceryIncome(tier: Int) = groceryDailyIncome[tier.coerceIn(1,3)-1]
    fun announcement(en: Boolean) = if (en) messageEn else messageBn

    companion object {
        const val CACHE_FILE = "remote-config.json"
        const val ENDPOINT = "https://raw.githubusercontent.com/stkshbdorg-lab/md-sabbir-hossen/main/sonar-gram/config.json"
        private const val MAX_BYTES = 16_384
        private const val MIN_MULTIPLIER = .25
        private const val MAX_MULTIPLIER = 4.0
        // A pending shipment keeps its quoted price even after a config change.
        internal fun validRiceQuote(price: Int) = price in
            (MarketBrain.limit(Good.RICE,0)*MIN_MULTIPLIER).roundToInt()..
            (MarketBrain.limit(Good.RICE,Int.MAX_VALUE)*MAX_MULTIPLIER).roundToInt()
        val DEFAULT = decode(JSONObject())

        private fun decode(o: JSONObject): RemoteConfig {
            fun integer(v: Any?, fallback: Int, bounds: IntRange): Int {
                val n = (v as? Number)?.toDouble() ?: return fallback
                return if (n.toInt().toDouble()==n && n.toInt() in bounds) n.toInt() else fallback
            }
            fun n(key: String, fallback: Int, bounds: IntRange) = integer(o.opt(key),fallback,bounds)
            fun multiplier(key: String): Float {
                val v = (o.opt(key) as? Number)?.toDouble() ?: return 1f
                return if (v in MIN_MULTIPLIER..MAX_MULTIPLIER) v.toFloat() else 1f
            }
            fun list(key: String, defaults: List<Int>, bounds: IntRange): List<Int> {
                val a = o.opt(key) as? JSONArray ?: return defaults
                return defaults.mapIndexed { i, value -> integer(a.opt(i),value,bounds) }
            }
            fun message(key: String) = (o.opt(key) as? String)?.trim()?.takeIf {
                it.length <= 280 && it.none { c -> c.isISOControl() }
            }.orEmpty()
            val w = o.optJSONObject("wages")
            return RemoteConfig(n("configVersion",1,1..Int.MAX_VALUE),
                (o.opt("gameVersion") as? String)?.takeIf { it.matches(Regex("[0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6}")) } ?: Official.VERSION_NAME,
                message("messageBn"),message("messageEn"),
                WorkerRole.entries.map { integer(w?.opt(it.name),it.wage,1..500) },
                multiplier("cropGrowMultiplier"),multiplier("cropPriceMultiplier"),multiplier("seedCostMultiplier"),
                list("dailyRewardTokens",Official.DAILY_TOKENS,0..500),
                n("questTokenReward",25,0..500),n("achievementTokenReward",10,0..500),n("festivalTokenReward",15,0..500),
                n("canalCostPerTile",100,1..2000),n("bridgeCostTaka",180,1..4000),n("bridgeCostWood",24,0..300),
                list("groceryDailyIncome",listOf(24,36,48),0..350),
                (o.opt("leaderboardUrl") as? String)?.takeIf { raw -> raw.length<=512 && runCatching {
                    val url=URL(raw); url.protocol=="https" && url.host.isNotBlank() && url.userInfo==null
                }.getOrDefault(false) } ?: Scores.DEFAULT)
        }

        private fun parseOrNull(raw: String): RemoteConfig? = try {
            if (raw.length > MAX_BYTES || raw.toByteArray().size > MAX_BYTES) null else {
                Syntax(raw).apply { value(0); space(); require(pos==raw.length) }
                val reader = JSONTokener(raw)
                val value = reader.nextValue()
                if (value is JSONObject && reader.nextClean().code == 0) decode(value) else null
            }
        } catch (_: Exception) { null }

        // Android JSONTokener also accepts comments, bare keys and missing array
        // elements. Reject those extensions before they can replace a good cache.
        private class Syntax(val input: String) {
            var pos = 0
            fun space() { while (pos<input.length && input[pos] in " \t\r\n") pos++ }
            fun take(c: Char): Boolean {
                space()
                if (input.getOrNull(pos)!=c) return false
                pos++
                return true
            }
            fun string() {
                require(take('"'))
                while (true) {
                    val c=input[pos++]
                    if (c=='"') return
                    require(c>=' ')
                    if (c=='\\') {
                        val e=input[pos++]
                        if (e=='u') repeat(4) { require(input[pos++] in "0123456789abcdefABCDEF") }
                        else require(e in "\"\\/bfnrt")
                    }
                }
            }
            fun digits() {
                val start=pos
                while (pos<input.length && input[pos] in '0'..'9') pos++
                require(pos>start)
            }
            fun value(depth: Int) {
                require(depth<=24)
                space()
                when (val c=input[pos]) {
                    '{','[' -> {
                        pos++
                        val end=if (c=='{') '}' else ']'
                        if (take(end)) return
                        do {
                            if (c=='{') { string(); require(take(':')) }
                            value(depth+1)
                        } while (take(','))
                        require(take(end))
                    }
                    '"' -> string()
                    't','f','n' -> {
                        val word=if(c=='t') "true" else if(c=='f') "false" else "null"
                        require(input.startsWith(word,pos)); pos+=word.length
                    }
                    else -> {
                        if (c=='-') pos++
                        if (input[pos]=='0') pos++ else digits()
                        if (input.getOrNull(pos)=='.') { pos++; digits() }
                        if (input.getOrNull(pos)=='e' || input.getOrNull(pos)=='E') {
                            pos++
                            if (input[pos]=='+' || input[pos]=='-') pos++
                            digits()
                        }
                    }
                }
            }
        }
        fun parse(raw: String) = parseOrNull(raw) ?: DEFAULT
        private fun cache(dir: File) = File(dir,CACHE_FILE)
        private fun cached(dir: File): RemoteConfig? = try {
            cache(dir).inputStream().use { parseOrNull(readBounded(it)) }
        } catch (_: Exception) { null }

        /** Called from background work only. Network failures preserve the last good cache. */
        fun refresh(dir: File, fetch: () -> String? = { download(ENDPOINT) }): RemoteConfig {
            val raw = try { fetch() } catch (_: Exception) { null }
            val config = raw?.let(::parseOrNull) ?: return cached(dir) ?: DEFAULT
            try {
                dir.mkdirs()
                val temp = File.createTempFile("remote-config-", ".tmp", dir)
                try {
                    temp.writeText(raw)
                    check(temp.renameTo(cache(dir)))
                } finally { temp.delete() }
            } catch (_: Exception) { /* Valid config still applies for this session. */ }
            return config
        }

        private fun readBounded(input: java.io.InputStream): String {
            val output = ByteArrayOutputStream()
            val chunk = ByteArray(4096)
            while (true) {
                val count = input.read(chunk)
                if (count < 0) return output.toString("UTF-8")
                require(count <= MAX_BYTES-output.size())
                output.write(chunk,0,count)
            }
        }

        internal fun download(endpoint:String): String? {
            val connection = URL(endpoint).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 4000; connection.readTimeout = 4000
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.setRequestProperty("User-Agent","SonarGram/1.2.9")
                connection.setRequestProperty("Accept","application/json")
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
                return connection.inputStream.use(::readBounded)
            } finally { connection.disconnect() }
        }

        internal fun loadCached(dir: File) = cached(dir) ?: DEFAULT
    }
}
