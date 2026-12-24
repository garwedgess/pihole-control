package eu.wedgess.piholecontrol.domain.model

/** @property unreadableEntries how many entries the Pi-hole sent that are missing here, because they made no sense. */
data class QueryLog(val entries: List<PiHoleLogsEntity>, val unreadableEntries: Int = 0)
