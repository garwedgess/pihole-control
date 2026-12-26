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
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.atomic.AtomicInteger

/**
 * Stores filter rules and answers like FTL 6.9 was measured to. It decodes "+" in a path as a space, creates a rule
 * that is changed but does not exist, and takes the domain of a changed rule from the path and never from the body. It
 * saves a rule before its groups, and keeps the rule when it does not know one of them.
 */
class FakeFilterRules {

    data class Rule(val type: PiHoleFilterRuleType, val domain: String)

    /** The settings of each rule. */
    val stored = ConcurrentHashMap<Rule, PiHoleAddFilterRuleRequestData>()

    /** The groups this Pi-hole has. Those of a rule that is stored by a test are not checked. */
    val groups = CopyOnWriteArraySet(listOf(DEFAULT_GROUP))

    /** A Pi-hole numbers every rule it creates, and keeps the number for as long as the rule exists. */
    private val ids = ConcurrentHashMap<Rule, Int>()
    private val lastId = AtomicInteger()

    fun store(type: PiHoleFilterRuleType, vararg domains: String) = domains.forEach {
        val settings = PiHoleAddFilterRuleRequestData(it, comment = "", groups = listOf(DEFAULT_GROUP), enabled = true)
        stored[Rule(type, it)] = settings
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
            "DELETE" -> if (remove(Rule(type, domain))) MockResponse(code = 204) else json(404, """{"took":0.1}""")
            else -> error("Unexpected ${request.method}")
        }
    }

    private fun add(type: PiHoleFilterRuleType, settings: PiHoleAddFilterRuleRequestData): MockResponse {
        val rule = Rule(type, settings.domain)
        return if (stored.containsKey(rule)) {
            json(400, databaseError("The item is already present"))
        } else {
            save(rule, settings, 201)
        }
    }

    private fun change(rule: Rule, settings: PiHoleAddFilterRuleRequestData): MockResponse {
        val keptGroups = settings.groups ?: stored[rule]?.groups
        return save(rule, settings.copy(domain = rule.domain, groups = keptGroups), 200)
    }

    private fun save(rule: Rule, settings: PiHoleAddFilterRuleRequestData, successCode: Int): MockResponse {
        val requestedGroups = settings.groups ?: listOf(DEFAULT_GROUP)
        val savedGroups = requestedGroups.takeWhile { it in groups }
        stored[rule] = settings.copy(groups = savedGroups)
        val areAllGroupsKnown = savedGroups.size == requestedGroups.size
        return if (areAllGroupsKnown) {
            json(successCode, accepted(dataOf(rule)))
        } else {
            json(400, databaseError("FOREIGN KEY constraint failed"))
        }
    }

    /** Removes a rule as the app or someone else would. Returns whether it existed. */
    fun remove(rule: Rule): Boolean {
        ids.remove(rule)
        return stored.remove(rule) != null
    }

    private fun listOfType(type: String): String {
        val rules = stored.keys.filter { it.type.type == type }.map { dataOf(it) }
        return Json.encodeToString(PiHoleFilterRulesResponseData(rules, took = 0.1))
    }

    fun dataOf(rule: Rule): PiHoleFilterRuleData {
        val settings = stored.getValue(rule)
        val id = ids.getOrPut(rule) { lastId.incrementAndGet() }
        return PiHoleFilterRuleData(
            domain = rule.domain,
            unicode = rule.domain,
            type = rule.type.type,
            kind = rule.type.kind,
            comment = settings.comment,
            groups = settings.groups.orEmpty(),
            enabled = settings.enabled,
            id = id,
            dateAdded = id.toLong(),
            dateModified = id.toLong()
        )
    }

    private fun RecordedRequest.settings() =
        Json.decodeFromString<PiHoleAddFilterRuleRequestData>(body?.utf8().orEmpty())

    companion object {
        private const val PREFIX = "/api/domains/"
        private const val DEFAULT_GROUP = 0

        private fun databaseError(hint: String) = """{"error":{"key":"database_error",""" +
            """"message":"Could not add to gravity database","hint":"$hint"},"took":0.1}"""

        fun accepted(rule: PiHoleFilterRuleData) = """{"domains":[${Json.encodeToString(rule)}],""" +
            """"processed":{"errors":[],"success":[{"item":${Json.encodeToString(rule.domain)}}]},"took":0.1}"""

        /** A Pi-hole can answer 200 or 201 and still refuse the rule. */
        fun refused(domain: String, error: String) = """{"domains":[],"processed":{"errors":[""" +
            """{"item":${Json.encodeToString(domain)},"error":"$error"}],"success":[]},"took":0.1}"""
    }
}
