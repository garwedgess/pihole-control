package eu.wedgess.piholecontrol.data.mappers

import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.data.model.responses.PiHoleGroupsResponseData
import eu.wedgess.piholecontrol.domain.model.GroupEntity
import eu.wedgess.piholecontrol.initThreeTen
import org.junit.Before
import org.junit.Test
import org.threeten.bp.Instant
import org.threeten.bp.ZoneId
import org.threeten.bp.format.DateTimeFormatter

class GroupMappersTest {

    @Before
    fun setup() {
        initThreeTen()
    }

    @Test
    fun `toGroupEntity maps all fields correctly`() {
        // Arrange
        val groupData = PiHoleGroupsResponseData.GroupData(
            id = 5,
            name = "Test Group",
            enabled = true,
            comment = "Test comment",
            dateAdded = 1620000000L,
            dateModified = 1630000000L
        )

        // Calculate expected date strings for comparison
        val expectedDateAdded = Instant.ofEpochSecond(1620000000L)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
            .replace("T", " ")

        val expectedDateModified = Instant.ofEpochSecond(1630000000L)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
            .replace("T", " ")

        // Act
        val result = groupData.toGroupEntity()

        // Assert
        assertThat(result).isInstanceOf(GroupEntity::class.java)
        assertThat(result.id).isEqualTo(5)
        assertThat(result.name).isEqualTo("Test Group")
        assertThat(result.enabled).isTrue()
        assertThat(result.comment).isEqualTo("Test comment")
        assertThat(result.dateAdded).isEqualTo(expectedDateAdded)
        assertThat(result.dateModified).isEqualTo(expectedDateModified)
    }
}
