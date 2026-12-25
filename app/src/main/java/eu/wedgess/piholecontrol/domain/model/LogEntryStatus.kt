package eu.wedgess.piholecontrol.domain.model

/** Which queries of the log the user wants to see. */
enum class LogEntryStatus(val categories: Set<LogAnswerCategoryEntity>) {
    ALL(LogAnswerCategoryEntity.entries.toSet()),
    ALLOWED(setOf(LogAnswerCategoryEntity.ALLOW, LogAnswerCategoryEntity.CACHE)),
    BLOCKED(setOf(LogAnswerCategoryEntity.BLOCK))
}
