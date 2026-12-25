package eu.wedgess.piholecontrol.domain.model

enum class FilterRuleTypeEntity(val isRegex: Boolean) {
    ALLOW(isRegex = false),
    DENY(isRegex = false),
    REGEX_ALLOW(isRegex = true),
    REGEX_DENY(isRegex = true)
}
