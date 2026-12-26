package com.teera.server

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason
import com.anthropic.models.messages.WebSearchTool20260318
import com.teera.room.TextAsk
import com.teera.room.TextLine
import com.teera.room.TextWriter
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.slf4j.LoggerFactory

/*
 * Item 4: who writes new lines for the admin page's «ولّد». Each needs a secret set in Render
 * (never in the app or the repository): ANTHROPIC_API_KEY for Claude, GEMINI_API_KEY for
 * Gemini. With both, Claude goes first and Gemini answers when Claude cannot. With neither,
 * the page draws on the built-in bank (TextIdeas.kt).
 */

/** The writers this server has keys for, first choice first. */
fun textWriters(env: (String) -> String? = System::getenv): List<TextWriter> {
    val out = mutableListOf<TextWriter>()
    env("ANTHROPIC_API_KEY")?.trim()?.takeIf { it.isNotEmpty() }?.let {
        runCatching { ClaudeWriter(env("TEERA_AI_MODEL")?.trim()?.ifEmpty { null } ?: ClaudeWriter.MODEL) }
            .onSuccess { out += it }
            .onFailure { e -> LoggerFactory.getLogger("TextWriters").warn("Claude could not start: {}", e.message) }
    }
    env("GEMINI_API_KEY")?.trim()?.takeIf { it.isNotEmpty() }?.let { key ->
        out += GeminiWriter(key, env("TEERA_GEMINI_MODEL")?.trim()?.ifEmpty { null } ?: GeminiWriter.MODEL)
    }
    LoggerFactory.getLogger("TextWriters").info("generate texts with: {}", out.map { it.name }.ifEmpty { listOf("the built-in bank") })
    return out
}

/** What every writer is told: the game, the voice, the list, and what is there already. */
internal object TextPrompt {
    val SYSTEM = """
        You write short texts for Teera (طيرة), an Iraqi dominoes game played four at a table, two against two,
        online and against bots. Players are Iraqis of every age. The game's voice is warm, playful Baghdadi
        Iraqi Arabic, the way friends talk at a café over tea (چاي): short, natural, a little teasing, never rude.
        Use Iraqi letters and words where Iraqis would (گ، چ، شكو، هسه، وين، يلا، اشتقنا). Game words players know:
        طيرة، طاولة، بول/بولات (the tiles)، الستات (6|6)، اكس، خاوة، سبلوش، شريك، گيم، الدوري، تذكرة الموسم، دنانير
        (the in-game coins, never real money).
        Rules: no real money, betting or gambling; no religion, politics, war or anything sad; no promises the game
        does not keep; no made-up items, prizes or numbers; at most one emoji in a line, often none; no hashtags;
        never repeat or lightly reword a line that is already in the list; every line different from the others.
        Use only the {placeholders} you are given, spelled exactly, and use them only where they read naturally.
    """.trimIndent()

    fun user(ask: TextAsk): String {
        val d = ask.def
        val shape = if (d.twoParts) "Each line has a title (at most ${d.titleMax} characters, shown in bold) and a body (at most ${d.bodyMax} characters)."
        else "Each line is one text of at most ${d.bodyMax} characters; leave title empty."
        val tokens = if (d.tokens.isEmpty()) "No placeholders for this list." else "Placeholders you may use: " + d.tokens.joinToString(" ") { "{$it}" } + "."
        val have = ask.existing.takeLast(60).joinToString("\n") { "- " + listOf(it.title, it.body).filter { s -> s.isNotBlank() }.joinToString(" | ") }
        return buildString {
            appendLine("List: ${d.name} (${d.about})")
            appendLine("What it is for: ${d.brief}")
            appendLine(shape)
            appendLine(tokens)
            if (ask.hint.isNotBlank()) appendLine("The developer's idea for this batch: ${ask.hint}")
            if (ask.web) appendLine("First look on the web for what popular mobile games send in such texts and for Iraqi expressions in use now, then write in Teera's own voice. Do not copy anyone's text.")
            appendLine("Lines already in the list (the voice to match, and what not to repeat):")
            appendLine(have.ifBlank { "(none yet)" })
            appendLine()
            append("Write ${ask.count} new lines.")
            if (ask.web) append(" Answer with only a JSON object: {\"lines\":[{\"title\":\"...\",\"body\":\"...\"}]}.")
        }
    }

    /** {"lines":[{title, body}]} anywhere in [text]. */
    fun parse(text: String): List<TextLine> {
        val start = text.indexOf('{'); val end = text.lastIndexOf('}')
        if (start < 0 || end <= start) return emptyList()
        val obj = runCatching { Json.parseToJsonElement(text.substring(start, end + 1)).jsonObject }.getOrNull() ?: return emptyList()
        val lines = (obj["lines"] as? JsonArray) ?: return emptyList()
        return lines.mapNotNull { e ->
            val o = e as? JsonObject ?: return@mapNotNull null
            TextLine(o["title"]?.jsonPrimitive?.content.orEmpty(), o["body"]?.jsonPrimitive?.content.orEmpty())
        }
    }

    /** The JSON schema of the answer. */
    val SCHEMA: JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") {
            putJsonObject("lines") {
                put("type", "array")
                putJsonObject("items") {
                    put("type", "object")
                    putJsonObject("properties") {
                        putJsonObject("title") { put("type", "string") }
                        putJsonObject("body") { put("type", "string") }
                    }
                    putJsonArray("required") { add(kotlinx.serialization.json.JsonPrimitive("title")); add(kotlinx.serialization.json.JsonPrimitive("body")) }
                    put("additionalProperties", false)
                }
            }
        }
        putJsonArray("required") { add(kotlinx.serialization.json.JsonPrimitive("lines")) }
        put("additionalProperties", false)
    }
}

/** Claude, through Anthropic's own Java library; the key is read from ANTHROPIC_API_KEY. */
class ClaudeWriter(private val model: String) : TextWriter {
    override val name = "claude"
    private val client: AnthropicClient = AnthropicOkHttpClient.builder().fromEnv().timeout(Duration.ofSeconds(120)).build()

    override fun write(ask: TextAsk): List<TextLine> {
        val b = MessageCreateParams.builder()
            .model(model)
            .maxTokens(16000L)
            .system(TextPrompt.SYSTEM)
            .addUserMessage(TextPrompt.user(ask))
        if (ask.web) {
            // Ideas from the web: a few searches, then the answer as JSON in the text.
            b.addTool(WebSearchTool20260318.builder().maxUses(3L).build())
            b.outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).build())
        } else {
            b.outputConfig(
                OutputConfig.builder().effort(OutputConfig.Effort.LOW)
                    .format(JsonOutputFormat.builder().schema(schemaOf(TextPrompt.SCHEMA)).build())
                    .build()
            )
        }
        val response = client.messages().create(b.build())
        val stop = response.stopReason().orElse(null)
        if (stop != StopReason.END_TURN) throw IllegalStateException("Claude stopped: $stop")
        val text = response.content().mapNotNull { it.text().orElse(null)?.text() }.lastOrNull().orEmpty()
        return TextPrompt.parse(text)
    }

    private fun schemaOf(o: JsonObject): JsonOutputFormat.Schema {
        val s = JsonOutputFormat.Schema.builder()
        o.forEach { (k, v) -> s.putAdditionalProperty(k, JsonValue.from(toJava(v))) }
        return s.build()
    }

    private fun toJava(e: kotlinx.serialization.json.JsonElement): Any? = when (e) {
        is JsonObject -> e.mapValues { toJava(it.value) }
        is JsonArray -> e.map { toJava(it) }
        is kotlinx.serialization.json.JsonNull -> null
        is kotlinx.serialization.json.JsonPrimitive -> if (e.isString) e.content else e.content.toBooleanStrictOrNull() ?: e.content.toLongOrNull() ?: e.content.toDoubleOrNull()
    }

    companion object {
        const val MODEL = "claude-opus-5-6"
    }
}

/** Gemini, through Google's plain web API; the key is read from GEMINI_API_KEY. */
class GeminiWriter(private val key: String, private val model: String) : TextWriter {
    override val name = "gemini"
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()

    override fun write(ask: TextAsk): List<TextLine> {
        val body = buildJsonObject {
            putJsonObject("systemInstruction") { putJsonArray("parts") { add(buildJsonObject { put("text", TextPrompt.SYSTEM) }) } }
            putJsonArray("contents") {
                add(buildJsonObject {
                    put("role", "user")
                    putJsonArray("parts") { add(buildJsonObject { put("text", TextPrompt.user(ask) + if (ask.web) "" else " Answer as JSON: {\"lines\":[{\"title\":\"...\",\"body\":\"...\"}]}.") }) }
                })
            }
            if (ask.web) putJsonArray("tools") { add(buildJsonObject { putJsonObject("google_search") {} }) }
            else putJsonObject("generationConfig") { put("responseMimeType", "application/json") }
        }
        val request = HttpRequest.newBuilder(URI("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"))
            .timeout(Duration.ofSeconds(90))
            .header("Content-Type", "application/json")
            .header("x-goog-api-key", key)
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
            .build()
        val answer = http.send(request, HttpResponse.BodyHandlers.ofString())
        if (answer.statusCode() != 200) throw IllegalStateException("Gemini answered ${answer.statusCode()}")
        val root = Json.parseToJsonElement(answer.body()).jsonObject
        val text = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray
            ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }.orEmpty()
        return TextPrompt.parse(text)
    }

    companion object {
        const val MODEL = "gemini-flash-latest"
    }
}
