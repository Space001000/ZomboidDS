package dev.zomboidds.companion.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MechanicsTest {
    private val jack = ToneLine("Jack 1/1", 1f)
    private val chance = ToneLine("Chance of success: 65%", 0.65f)

    @Test
    fun `Install's submenus become one list, with what every choice needs said once`() {
        fun tire(id: String, name: String) = PartOption(id, name, true, "tire", listOf(ToneLine("Tire - Regular 1/1", 1f), jack, chance))
        val install = partActions(listOf(PartOption("1", "Install", true, children = listOf(
            PartOption("1.1", "Tire - Old", false, "old", listOf(ToneLine("Tire - Old 0/1", 0f), jack, chance)),
            PartOption("1.2", "Tire - Regular", true, "tire", children = listOf(tire("1.2.1", "Tire - Regular (62%)"), tire("1.2.2", "Tire - Regular (35%)"))),
        )))).single()
        assertEquals(listOf(jack, chance), install.needs)
        assertEquals("what you have first", listOf("1.2.1", "1.2.2", "1.1"), install.choices.map { it.id })
        assertEquals("Tire - Regular", install.choices[0].name)
        assertEquals(62, install.choices[0].condition)
        assertTrue(install.choices.all { it.needs.isEmpty() })
        assertTrue(install.choices[2].lacking && !install.choices[2].enabled && !install.choices[0].lacking)
    }

    @Test
    fun `Repair's choices keep what's different between them`() {
        val torch = ToneLine("Blowtorch 3/3", 1f)
        val repair = partActions(listOf(PartOption("1", "Repair", true, children = listOf(
            PartOption("1.1", "1 Metal Sheet", true, lines = listOf(chance, torch)),
            PartOption("1.2", "2 Small Metal Sheet", false, lines = listOf(torch, ToneLine("Small Metal Sheet 0/2", 0f))),
        )))).single()
        assertEquals(listOf(torch), repair.needs)
        assertEquals(listOf(chance), repair.choices[0].needs)
        assertEquals(listOf(ToneLine("Small Metal Sheet 0/2", 0f)), repair.choices[1].needs)
        assertTrue(!repair.choices[1].lacking)
    }

    @Test
    fun `a tap picks the part it's in, or the nearest`() {
        fun part(id: String, box: PartBox?) = PicturePart(id, emptyList(), 50, false, box)
        val picture = CarPicture("base", listOf(
            part("tire", PartBox(60f, 180f, 70f, 240f)), part("brake", PartBox(10f, 210f, 40f, 240f)), part("headlight", null),
        ))
        assertEquals("tire", picture.partAt(65f, 200f, 30f))
        assertEquals("brake", picture.partAt(45f, 220f, 30f))
        assertEquals("tire", picture.partAt(80f, 250f, 30f))
        assertNull(picture.partAt(150f, 400f, 30f))
    }
}
