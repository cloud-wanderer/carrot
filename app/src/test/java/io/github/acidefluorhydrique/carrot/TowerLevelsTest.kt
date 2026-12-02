// SPDX-FileCopyrightText: 2026 AcideFluorhydrique
// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.acidefluorhydrique.carrot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TowerLevelsTest {

    private val map = GameMap()

    private fun tower(type: TowerType, level: Int) = Tower(0, 0, type, map).also { it.level = level }

    private fun upTo(type: TowerType): List<Tower> = (1..type.maxLevel).map { tower(type, it) }

    /** 原本三級的數值：傷害、間隔、升級價、射程。 */
    private val oldValues = mapOf(
        TowerType.ARROW to listOf(listOf(6, 34, 55), listOf(9, 28, 115), listOf(12, 22, 170)),
        TowerType.ICE to listOf(listOf(2, 47, 65), listOf(3, 39, 135), listOf(4, 31, 205)),
        TowerType.BOMB to listOf(listOf(9, 75, 95), listOf(14, 65, 195), listOf(19, 55, 290)),
        TowerType.MOON to listOf(listOf(1, 64, 85), listOf(1, 58, 170), listOf(1, 52, 255)),
        TowerType.POISON to listOf(listOf(2, 64, 105), listOf(3, 56, 215), listOf(4, 48, 325)),
        TowerType.ROCKET to listOf(listOf(15, 107, 135), listOf(22, 94, 275), listOf(29, 81, 410)),
        TowerType.LIGHT to listOf(listOf(6, 53, 145), listOf(9, 44, 295), listOf(12, 35, 445)),
        TowerType.SUN to listOf(listOf(4, 59, 125), listOf(6, 52, 250), listOf(8, 45, 375))
    )

    @Test
    fun firstThreeLevelsKeepTheirValues() {
        for ((type, rows) in oldValues) {
            for ((i, row) in rows.withIndex()) {
                val t = tower(type, i + 1)
                assertEquals("$type L${i + 1}", row, listOf(t.damage, t.attackInterval, t.upgradeCost))
            }
        }
        val ice = (1..3).map { tower(TowerType.ICE, it) }
        assertEquals(listOf(0.54f, 0.46f, 0.38f), ice.map { it.slowFactor })
        assertEquals(listOf(80, 100, 120), ice.map { it.slowDuration })
        val moon = (1..3).map { tower(TowerType.MOON, it) }
        assertEquals(listOf(0.8f, 0.74f, 0.68f), moon.map { it.auraSlowFactor })
        assertEquals(listOf(90, 110, 130), moon.map { it.auraSlowDuration })
        assertEquals(listOf(190, 230, 270), (1..3).map { tower(TowerType.POISON, it).poisonDuration })
        assertEquals(listOf(2, 3, 4), (1..3).map { tower(TowerType.POISON, it).poisonDamage })
        assertEquals(listOf(2, 3, 4), (1..3).map { tower(TowerType.LIGHT, it).chainTargets })
        val splash = (1..3).map { tower(TowerType.BOMB, it).splashCells }
        for ((got, want) in splash.zip(listOf(1.4f, 1.6f, 1.8f))) assertEquals(want, got, 1e-5f)
    }

    @Test
    fun sellValueKeepsSixtyFivePercent() {
        val t = tower(TowerType.ARROW, 1)
        for ((invested, refund) in listOf(50 to 32, 105 to 68, 220 to 143, 375 to 243, 570 to 370)) {
            t.invested = invested
            assertEquals(refund, t.sellValue)
        }
        t.invested = 1_000_000
        assertEquals(650_000.0, t.sellValue.toDouble(), 1.0)
    }

    @Test
    fun maxLevelsAndCaps() {
        for (type in TowerType.values()) {
            val expected = when (type) {
                TowerType.ICE -> 6
                TowerType.MOON -> 12
                else -> 99
            }
            assertEquals(type.name, expected, type.maxLevel)
            assertFalse(tower(type, type.maxLevel - 1).isMaxLevel)
            assertTrue(tower(type, type.maxLevel).isMaxLevel)
        }
        assertEquals(0.14f, tower(TowerType.ICE, 6).slowFactor, 1e-6f)
        assertEquals(0.14f, tower(TowerType.MOON, 12).auraSlowFactor, 1e-6f)
        assertEquals(10, tower(TowerType.LIGHT, 99).chainTargets)
        assertEquals(1.8f, tower(TowerType.BOMB, 99).splashCells, 1e-6f)
    }

    @Test
    fun upgradesStayMonotonicAndBounded() {
        for (type in TowerType.values()) {
            val towers = upTo(type)
            var invested = type.baseCost.toLong()
            for ((i, t) in towers.withIndex()) {
                assertTrue("$type L${t.level} interval", t.attackInterval >= 1)
                assertTrue("$type L${t.level} cost", t.upgradeCost > 0)
                if (t.level >= 3) assertEquals("$type L${t.level} range", type.rangeCells(3), t.rangeCells, 0f)
                invested += t.upgradeCost
                if (i == 0) continue
                val prev = towers[i - 1]
                assertTrue("$type L${t.level} damage", t.damage >= prev.damage)
                assertTrue("$type L${t.level} interval", t.attackInterval <= prev.attackInterval)
                assertTrue("$type L${t.level} cost", t.upgradeCost > prev.upgradeCost)
                assertTrue("$type L${t.level} dps", t.dps >= prev.dps)
                assertTrue("$type L${t.level} slow", t.slowFactor <= prev.slowFactor)
                assertTrue("$type L${t.level} aura", t.auraSlowFactor <= prev.auraSlowFactor)
                assertTrue("$type L${t.level} poison time", t.poisonDuration == tower(type, 3).poisonDuration || i < 3)
                assertTrue("$type L${t.level} poison dmg", t.poisonDamage >= prev.poisonDamage)
            }
            assertTrue("$type invested overflows Int", invested < Int.MAX_VALUE)
            assertEquals(type.rangeCells(3), type.rangeCells(type.maxLevel), 0f)
        }
    }

    @Test
    fun intervalIsClampedAtItsMinimum() {
        val floors = mapOf(
            TowerType.ARROW to 10, TowerType.ICE to 12, TowerType.BOMB to 20, TowerType.MOON to 30,
            TowerType.POISON to 16, TowerType.ROCKET to 40, TowerType.LIGHT to 14, TowerType.SUN to 20
        )
        for ((type, floor) in floors) {
            val last = tower(type, type.maxLevel).attackInterval
            assertTrue("$type below floor", last >= floor)
            if (type.maxLevel == 99) assertEquals(type.name, floor, last)
        }
        assertEquals(270, tower(TowerType.POISON, 99).poisonDuration)
    }

    @Test
    fun upgradeStopsAtMaxLevel() {
        val t = tower(TowerType.ICE, 5)
        t.upgrade()
        assertEquals(6, t.level)
        val invested = t.invested
        t.upgrade()
        assertEquals(6, t.level)
        assertEquals(invested, t.invested)
    }
}
