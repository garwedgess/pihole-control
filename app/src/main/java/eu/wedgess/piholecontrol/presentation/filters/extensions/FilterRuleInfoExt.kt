package eu.wedgess.piholecontrol.presentation.filters.extensions

import eu.wedgess.piholecontrol.domain.model.FilterRuleEntity
import eu.wedgess.piholecontrol.presentation.filters.model.FilterRuleDraft
import eu.wedgess.piholecontrol.presentation.filters.tab.model.FilterRuleInfo

fun FilterRuleEntity.toInfo() = FilterRuleInfo(
    connection = this.connection,
    id = this.id,
    enabled = this.enabled,
    comment = this.comment,
    dateAdded = this.dateAdded,
    dateModified = this.dateModified,
    domain = this.domain,
    groups = this.groups,
    type = this.type
)

fun FilterRuleInfo.toDraft() = FilterRuleDraft(
    type = type,
    domain = domain,
    groups = groups.toSet(),
    comment = comment.orEmpty(),
    enabled = enabled
)
