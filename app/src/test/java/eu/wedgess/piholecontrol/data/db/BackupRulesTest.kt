package eu.wedgess.piholecontrol.data.db

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import eu.wedgess.piholecontrol.R
import org.junit.Test
import org.junit.runner.RunWith
import org.xmlpull.v1.XmlPullParser

/**
 * PHC-016. The database holds values that only this installation can read, so it is not backed up or transferred. What
 * a manufacturer's own transfer tool does with these rules cannot be tested here.
 */
@RunWith(AndroidJUnit4::class)
class BackupRulesTest {

    @Test
    fun `a full backup leaves out the database`() {
        assertThat(excluded(R.xml.backup_rules))
            .containsExactly("full-backup-content database", "full-backup-content device_database")
    }

    @Test
    fun `cloud backup and device transfer leave out the database`() {
        assertThat(excluded(R.xml.data_extraction_rules)).containsExactly(
            "cloud-backup database",
            "cloud-backup device_database",
            "device-transfer database",
            "device-transfer device_database"
        )
    }

    /** Each excluded domain, after the name of the section that excludes it. */
    private fun excluded(resource: Int): List<String> {
        val parser = ApplicationProvider.getApplicationContext<Context>().resources.getXml(resource)
        var section = ""
        val found = mutableListOf<String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            if (parser.name == "exclude") {
                assertThat(parser.getAttributeValue(null, "path")).isAnyOf(".", null)
                found += "$section ${parser.getAttributeValue(null, "domain")}"
            } else {
                section = parser.name
            }
        }
        return found
    }
}
