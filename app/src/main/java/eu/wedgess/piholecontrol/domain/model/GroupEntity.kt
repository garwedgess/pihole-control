package eu.wedgess.piholecontrol.domain.model

/** @property id numbers this group on its own Pi-hole only. Another Pi-hole can use the number for something else. */
data class GroupEntity(
    val name: String,
    val comment: String?,
    val enabled: Boolean,
    val id: Int,
    val dateAdded: String,
    val dateModified: String
) {
    companion object {
        /** The group every Pi-hole has. It can be renamed and turned off, but not removed. */
        const val DEFAULT_ID = 0
    }
}
