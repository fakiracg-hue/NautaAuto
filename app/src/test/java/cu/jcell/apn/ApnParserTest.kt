package cu.jcell.apn

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApnParserTest {
    @Test fun parsesRows() {
        val out = "Row: 0 _id=12, name=NAUTA, apn=nauta, numeric=36801\nRow: 1 _id=15, name=Otro, apn=nauta, numeric=\n"
        val list = ApnParser.parse(out)
        assertEquals(2, list.size)
        assertEquals(12L, list[0].id)
        assertEquals("NAUTA", list[0].name)
        assertEquals("36801", list[0].numeric)
    }

    @Test fun ignoresOtherApns() {
        assertTrue(ApnParser.parse("Row: 0 _id=3, name=Internet, apn=etecsa, numeric=36801").isEmpty())
        assertTrue(ApnParser.parse("").isEmpty())
    }

    @Test fun queryOkDetection() {
        assertTrue(ApnParser.isQueryOk("No result found."))
        assertTrue(ApnParser.isQueryOk("Row: 0 _id=1, name=NAUTA, apn=nauta, numeric=36801"))
        assertFalse(ApnParser.isQueryOk("Error while accessing provider: Permission Denial"))
    }

    @Test fun queryCommandIsCaseInsensitive() {
        assertTrue(ApnConfig.QUERY_COMMAND.contains("LIKE 'nauta'"))
        assertTrue(ApnConfig.QUERY_COMMAND.contains("--projection _id:name:apn:numeric"))
    }
}
