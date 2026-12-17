package com.mdmesh.policy.homescreen

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeRowsTest {
    private val phone = "com.samsung.android.dialer"
    private val messages = "com.samsung.android.messaging"
    private val camera = "com.sec.android.app.camera"
    private val files = "com.sec.android.app.myfiles"
    private val erp = "in.unformat.erp"
    private val layout = listOf(listOf(phone, messages, camera, files), listOf(erp))

    @Test fun `the layout's rows from the bottom, then the other apps after the last one`() {
        val apps = listOf("a.calc", camera, "b.clock", erp, messages, files, phone)
        assertEquals(
            listOf(listOf(phone, messages, camera, files), listOf(erp, "a.calc", "b.clock")),
            HomeRows.arrange(apps, layout, columns = 4),
        )
    }

    @Test fun `other apps fill the last layout row, then rows above it`() {
        val others = (1..6).map { "x.app$it" }
        val rows = HomeRows.arrange(listOf(phone, messages, camera, files, erp) + others, layout, columns = 4)
        assertEquals(listOf(erp, "x.app1", "x.app2", "x.app3"), rows[1])
        assertEquals(listOf("x.app4", "x.app5", "x.app6"), rows[2])
        assertEquals(3, rows.size)
    }

    @Test fun `an app not on the page is skipped, an app named twice is placed once`() {
        val twice = listOf(listOf(phone, "gone.app", camera), listOf(phone, erp))
        val rows = HomeRows.arrange(listOf(phone, camera, erp), twice, 4)
        assertEquals(listOf(listOf(phone, camera), listOf(erp)), rows)
    }

    @Test fun `a layout row wider than the screen goes on in the row above`() {
        val five = listOf(phone, messages, camera, files, erp)
        val rows = HomeRows.arrange(five, listOf(five), 3)
        assertEquals(listOf(listOf(phone, messages, camera), listOf(files, erp)), rows)
    }

    @Test fun `no layout app on the page, the apps go in order from the bottom row`() {
        assertEquals(listOf(listOf("a", "b"), listOf("c")), HomeRows.arrange(listOf("a", "b", "c"), layout, 2))
    }

    @Test fun `rows are kept as text and read back`() {
        assertEquals("a,b;c", HomeLook.encodeRows(listOf(listOf("a", "b"), emptyList(), listOf("c"))))
        assertEquals(listOf(listOf("a", "b"), listOf("c")), HomeLook.decodeRows("a,b;;c"))
        assertEquals(emptyList<List<String>>(), HomeLook.decodeRows(null))
    }
}
