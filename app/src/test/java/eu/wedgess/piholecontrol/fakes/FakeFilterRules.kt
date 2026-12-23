package eu.wedgess.piholecontrol.fakes

import eu.wedgess.piholecontrol.data.model.enums.PiHoleFilterRuleType
import eu.wedgess.piholecontrol.data.model.requests.PiHoleAddFilterRuleRequestData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleFilterRulesResponseData
import eu.wedgess.piholecontrol.data.model.responses.PiHoleFilterRulesResponseData.PiHoleFilterRuleData
import eu.wedgess.piholecontrol.fakes.FakePiHole.Companion.json
import kotlinx.serialization.json.Json
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Stores filter rules and answers like FTL 6.9 was measured to. It decodes "+" in a path as a space, creates a rule
 * that is changed but does not exist, and takes the domain of a changed rule from the path and never from the body.
 */
class FakeFilterRules {

    data class Rule(val type: PiHoleFilterRuleType, val domain: String)

    /** The settings of each rule. */
    val stored = ConcurrentHashMap<Rule, PiHoleAddFilterRuleRequestData>()

    fun store(type: PiHoleFilterRuleType, vararg domains: String) = domains.forEach {
        stored[Rule(type, it)] = PiHoleAddFilterRuleRequestData(it, comment = "", groups = listOf(0), enabled = true)
    }

    fun domains(type: PiHoleFilterRuleType) = stored.keys.filter { it.type == type }.map { it.domain }

    fun answer(request: RecordedRequest): MockResponse? {
        val path = request.target.substringBefore('?')
        if (!path.startsWith(PREFIX)) return null
        val segments = path.removePrefix(PREFIX).split('/', limit = 3)
        if (request.method == "GET") return json(200, listOfType(segments.first()))
        val type = PiHoleFilterRuleType[segments[0], segments[1]]
        val domain = URLDecoder.decode(segments.getOrElse(2) { "" }, "UTF-8")
        return when (request.method) {
            "POST" -> add(type, request.settings())
            "PUT" -> change(Rule(type, domain), request.settings())
            "DELETE" -> if (stored.remove(
                    Rule(type, domain)
                ) == null
            ) {
                json(404, """{"took":0.1}""")
            } else {
                MockResponse(code = 204)
            }
            else -> error("Unexpected ${request.method}")
        }
    }

    private fun add(type: PiHoleFilterRuleType, settings: PiHoleAddFilterRuleRequestData): MockResponse {
        val isNew = stored.putIfAbsent(Rule(type, settings.domain), settings) == null
        return if (isNew) json(201, accepted(settings.domain)) else json(400, ALREADY_PRESENT)
    }

    private fun change(rule: Rule, settings: PiHoleAddFilterRuleRequestData): MockResponse {
        stored[rule] = settings
        return json(200, accepted(rule.domain))
    }

    private fun listOfType(type: String): String {
        val rules = stored.entries.filter { it.key.type.type == type }.mapIndexed { index, (rule, settings) ->
            PiHoleFilterRuleData(
                domain = rule.domain,
                unicode = rule.domain,
                type = rule.type.type,
                kind = rule.type.kind,
                comment = settings.comment,
                groups = settings.groups,
                enabled = settings.enabled,
                id = index,
                dateAdded = index.toLong(),
                dateModified = index.toLong()
            )
        }
        return Json.encodeToString(PiHoleFilterRulesResponseData(rules, took = 0.1))
    }

    private fun RecordedRequest.settings() =
        Json.decodeFromString<PiHoleAddFilterRuleRequestData>(body?.utf8().orEmpty())

    companion object {
        private const val PREFIX = "/api/domains/"
        private const val ALREADY_PRESENT = """{"error":{"key":"database_error",""" +
            """"message":"Could not add to gravity database","hint":"The item is already present"},"took":0.1}"""

        fun accepted(domain: String) =
            """{"domains":[],"processed":{"errors":[],"success":[{"item":${Json.encodeToString(
                domain
            )}}]},"took":0.1}"""

        /** A Pi-hole can answer 200 or 201 and still refuse the rule. */
        fun refused(domain: String, error: String) = """{"domains":[],"processed":{"errors":[""" +
            """{"item":${Json.encodeToString(domain)},"error":"$error"}],"success":[]},"took":0.1}"""
    }
}
