package com.jskaleel.epub.data.dictionary

import com.jskaleel.epub.model.MeaningGroup
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Bodies cut down from real answers. Robolectric because articles are read with Android's Html. */
@RunWith(RobolectricTestRunner::class)
class SorkuvaiParserTest {
    @Test
    fun `an English word gets its Tamil meanings, merged by subject with general first`() {
        val result = SorkuvaiParser.parse(
            "run",
            """{"lang":"en","status":"Success","TotalCount":1553079,"list2":"",
            "list1":[{"category":"engineering-பொறியியல்","list":[{"EnWo":"run","TaWo":"(பணி) ஓட்டம்","POS":"noun"}]}],
            "list3":[{"category":"general-பொது","list":[{"EnWo":"run","TaWo":"ஓட்டு,ஓடு; நடத்து.","POS":"noun"}]}],
            "list4":[{"category":"general-பொது","list":[{"EnWo":"run","TaWo":"ஓடு, இயக்கு","POS":"null"}]}]}""",
        )
        assertEquals(
            listOf(
                MeaningGroup("பொது · general", listOf("ஓட்டு", "ஓடு", "நடத்து", "இயக்கு")),
                MeaningGroup("பொறியியல் · engineering", listOf("(பணி) ஓட்டம்")),
            ),
            result.groups,
        )
    }

    @Test
    fun `a Tamil word gets its English meanings and the lexicon article as plain text`() {
        val result = SorkuvaiParser.parse(
            "அன்பு",
            """{"lang":"ta","list1":[{"category":"general-பொது","list":[{"EnWo":"love,Love","TaWo":"அன்பு"}]}],
            "list2":[{"category":"general-பொது","list":
            ["<b style='color:#32cd32;'>அன்பு</b><BR>aṉpu,<BR><BR><BR>1. நேசம்;&nbsp;<BR><Italics>love</Italics><BR>"]}]}""",
        )
        assertEquals(listOf(MeaningGroup("பொது · general", listOf("love"))), result.groups)
        assertEquals(listOf("அன்பு\naṉpu,\n\n1. நேசம்;\nlove"), result.articles)
    }

    @Test
    fun `no match is an empty result`() {
        val body = """{"list1":"","list2":"","lang":"en","status":"No Result Found"}"""
        assertTrue(SorkuvaiParser.parse("zzqqxx", body).isEmpty)
    }

    @Test
    fun `an error page is a failure, not an empty result`() {
        assertThrows(IOException::class.java) { SorkuvaiParser.parse("run", "<html>Down</html>") }
        assertThrows(IOException::class.java) { SorkuvaiParser.parse("run", "") }
    }
}
