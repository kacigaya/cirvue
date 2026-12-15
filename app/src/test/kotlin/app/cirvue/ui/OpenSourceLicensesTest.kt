package app.cirvue.ui

import app.cirvue.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class OpenSourceLicensesTest {
    private fun rawFile(id: Int): File {
        val name = R.raw::class.java.fields.single { it.getInt(null) == id }.name
        return File("src/main/res/raw/$name.txt")
    }

    @Test fun everyEntryHasLicenseText() {
        for (license in OpenSourceLicenses) {
            val file = rawFile(license.text)
            assertTrue(file.path, file.isFile && file.readText().isNotBlank())
        }
        assertTrue(rawFile(R.raw.license_cirvue).readText().contains("GNU GENERAL PUBLIC LICENSE"))
    }

    @Test fun noGroupIsEmptyOrRepeated() {
        for (license in OpenSourceLicenses) assertFalse(license.name, license.entries.isEmpty())
        assertEquals(OpenSourceLicenses.size, OpenSourceLicenses.map { it.name }.toSet().size)
        assertEquals(OpenSourceLicenses.size, OpenSourceLicenses.map { it.text }.toSet().size)
    }

    @Test fun paragraphsJoinWrappedLines() {
        assertEquals(
            listOf("Apache License Version 2.0", "1. Definitions. \"License\" shall mean"),
            licenseParagraphs("   Apache License\n   Version 2.0\n\n  \n1. Definitions.\n\"License\" shall mean\n"),
        )
    }
}
