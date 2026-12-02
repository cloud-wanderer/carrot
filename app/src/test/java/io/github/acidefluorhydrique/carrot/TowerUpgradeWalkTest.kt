// SPDX-FileCopyrightText: 2026 AcideFluorhydrique
// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.acidefluorhydrique.carrot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 逐級走過 1..maxLevel，檢查每一級的數值是否單調、有界、沒有溢位。
 * 第 1–3 級的原始公式另見 [TowerOriginalFormulaTest]。
 */
class TowerUpgradeWalkTest {

    private val map = GameMap()

    private fun tower(type: TowerType, level: Int) = Tower(0, 0, type, map).also { it.level = level }

    private val intervalFloor = mapOf(
        TowerType.ARROW to 10, TowerType.ICE to 12, TowerType.BOMB to 20, TowerType.MOON to 30,
        TowerType.POISON to 16, TowerType.ROCKET to 40, TowerType.LIGHT to 14, TowerType.SUN to 20
    )

    @Test
    fun maxLevelsArePerType() {
        assertEquals(6, TowerType.ICE.maxLevel)
        assertEquals(12, TowerType.MOON.maxLevel)
        for (type in TowerType.values().filter { it != TowerType.ICE && it != TowerType.MOON }) {
            assertEquals(type.name, 99, type.maxLevel)
        }
    }

    @Test
    fun isMaxLevelOnlyAtMaxLevel() {
        for (type in TowerType.values()) {
            for (l in 1..type.maxLevel) {
                assertEquals("$type L$l", l == type.maxLevel, tower(type, l).isMaxLevel)
            }
        }
    }

    @Test
    fun walkIsMonotonicAndBounded() {
        for (type in TowerType.values()) {
            val towers = (1..type.maxLevel).map { tower(type, it) }
            var prev: Tower? = null
            for (t in towers) {
                val where = "$type L${t.level}"
                assertTrue("$where damage > 0", t.damage > 0)
                assertTrue("$where upgradeCost > 0", t.upgradeCost > 0)
                assertTrue("$where interval > 0", t.attackInterval > 0)
                assertTrue("$where interval >= floor", t.attackInterval >= intervalFloor.getValue(type))
                assertTrue("$where chain <= 10", t.chainTargets <= 10)
                assertTrue("$where chain >= 1", t.chainTargets >= 1)
                assertTrue("$where dps >= 0", t.dps >= 0)
                if (prev != null) {
                    assertTrue("$where damage non-decreasing", t.damage >= prev.damage)
                    assertTrue("$where upgradeCost non-decreasing", t.upgradeCost >= prev.upgradeCost)
                    assertTrue("$where interval non-increasing", t.attackInterval <= prev.attackInterval)
                    assertTrue("$where poisonDamage non-decreasing", t.poisonDamage >= prev.poisonDamage)
                    assertTrue("$where chain non-decreasing", t.chainTargets >= prev.chainTargets)
                    assertTrue("$where slowFactor non-increasing", t.slowFactor <= prev.slowFactor + 1e-6f)
                    assertTrue("$where auraSlow non-increasing", t.auraSlowFactor <= prev.auraSlowFactor + 1e-6f)
                    assertTrue("$where slowDuration non-decreasing", t.slowDuration >= prev.slowDuration)
                    assertTrue("$where auraDuration non-decreasing", t.auraSlowDuration >= prev.auraSlowDuration)
                }
                prev = t
            }
        }
    }

    @Test
    fun frozenStatsStopGrowingAfterLevelThree() {
        val ref = 3
        for (type in TowerType.values()) {
            val at3 = tower(type, ref)
            for (l in ref..type.maxLevel) {
                val t = tower(type, l)
                assertEquals("$type L$l range", at3.rangeCells, t.rangeCells, 0f)
                assertEquals("$type L$l range (range px)", at3.range, t.range, 0f)
                assertEquals("$type L$l splash", at3.splashCells, t.splashCells, 0f)
                assertEquals("$type L$l poisonDuration", at3.poisonDuration, t.poisonDuration)
            }
        }
        assertEquals(270, tower(TowerType.POISON, 3).poisonDuration)
        assertEquals(270, tower(TowerType.POISON, 99).poisonDuration)
    }

    @Test
    fun slowFactorsStayInsideUnitIntervalAndDurationsAreCapped() {
        for (l in 1..TowerType.ICE.maxLevel) {
            val t = tower(TowerType.ICE, l)
            assertTrue("ICE L$l slow in (0,1)", t.slowFactor > 0f && t.slowFactor < 1f)
            assertTrue("ICE L$l slowDuration <= 180", t.slowDuration <= Tower.ICE_MAX_SLOW_FRAMES)
        }
        for (l in 1..TowerType.MOON.maxLevel) {
            val t = tower(TowerType.MOON, l)
            assertTrue("MOON L$l aura in (0,1)", t.auraSlowFactor > 0f && t.auraSlowFactor < 1f)
            assertTrue("MOON L$l auraDuration <= 300", t.auraSlowDuration <= Tower.MOON_MAX_SLOW_FRAMES)
        }
        // 上限剛好碰到的那一級
        assertEquals(0.14f, tower(TowerType.ICE, 6).slowFactor, 1e-6f)
        assertEquals(180, tower(TowerType.ICE, 6).slowDuration)
        assertEquals(0.14f, tower(TowerType.MOON, 12).auraSlowFactor, 1e-6f)
        assertEquals(300, tower(TowerType.MOON, 12).auraSlowDuration)
    }

    @Test
    fun iconicCapsAreReachedAndFloorsHold() {
        for ((type, floor) in intervalFloor) {
            val last = tower(type, type.maxLevel).attackInterval
            assertTrue("$type at max below floor $floor: $last", last >= floor)
            assertEquals("$type floor reached at max", floor, last)
        }
    }

    @Test
    fun chainCapsAtTenForTesla() {
        assertEquals(10, tower(TowerType.LIGHT, 9).chainTargets)
        assertEquals(10, tower(TowerType.LIGHT, 10).chainTargets)
        assertEquals(10, tower(TowerType.LIGHT, 99).chainTargets)
    }

    @Test
    fun noIntOverflowAndSellValueIsSane() {
        for (type in TowerType.values()) {
            var invested = type.baseCost.toLong()
            val t = tower(type, 1)
            for (l in 1 until type.maxLevel) {
                invested += tower(type, l).upgradeCost
                assertTrue("$type invested must fit Int at L$l", invested < Int.MAX_VALUE)
            }
            // 用 upgrade() 真的跑一遍
            t.invested = type.baseCost
            var expected = type.baseCost.toLong()
            while (!t.isMaxLevel) {
                expected += t.upgradeCost
                t.upgrade()
            }
            assertEquals("$type invested after walk", expected, t.invested.toLong())
            assertEquals("$type level at max", type.maxLevel, t.level)
            assertTrue("$type invested positive", t.invested > 0)
            assertTrue("$type sellValue positive", t.sellValue > 0)
            assertTrue("$type sellValue <= invested", t.sellValue <= t.invested)
        }
    }

    @Test
    fun upgradeAtMaxIsNoOp() {
        for (type in TowerType.values()) {
            val t = tower(type, type.maxLevel)
            val before = t.invested
            t.upgrade()
            t.upgrade()
            assertEquals("$type level", type.maxLevel, t.level)
            assertEquals("$type invested", before, t.invested)
        }
    }

    @Test
    fun repeatedUpgradeAccumulatesInvestedExactly() {
        val t = tower(TowerType.MOON, 1)
        t.invested = TowerType.MOON.baseCost
        var expected = TowerType.MOON.baseCost
        for (step in 1..11) {
            expected += t.upgradeCost
            t.upgrade()
            assertEquals("after $step upgrades", expected, t.invested)
            assertEquals(step + 1, t.level)
        }
        assertTrue(t.isMaxLevel)
        t.upgrade()
        assertEquals(expected, t.invested)
    }

    @Test
    fun upgradeCostIsIntegerAndMultipleOfFive() {
        for (type in TowerType.values()) {
            for (l in 1..type.maxLevel) {
                val c = tower(type, l).upgradeCost
                assertEquals("$type L$l multiple of 5", 0, c % 5)
            }
        }
    }

    @Test
    fun restoreClampsLevelToTypeMax() {
        val cell = firstPlaceableCell()
        assertNotNull(cell)
        val (col, row) = cell!!
        val cases = listOf(
            Triple("ARROW", 0, 1),
            Triple("ARROW", -5, 1),
            Triple("ARROW", 1000, 99),
            Triple("ARROW", 50, 50),
            Triple("ICE", 50, 6),
            Triple("ICE", 6, 6),
            Triple("MOON", 50, 12),
            Triple("MOON", 12, 12),
            Triple("POISON", 1000, 99)
        )
        for ((typeName, saved, expected) in cases) {
            val gm = GameMap()
            val mgr = TowerManager(gm)
            mgr.restore(
                listOf(
                    TowerSnapshot(
                        col = col, row = row, type = typeName, level = saved,
                        cooldown = 0, aimAngle = -45f, invested = 0, targetMode = "FIRST"
                    )
                )
            )
            assertEquals("$typeName saved $saved", 1, mgr.towers.size)
            assertEquals("$typeName saved $saved", expected, mgr.towers[0].level)
        }
    }

    private fun firstPlaceableCell(): Pair<Int, Int>? {
        val gm = GameMap()
        for (row in 0 until GameMap.ROWS) for (col in 0 until GameMap.COLS) {
            if (gm.canPlaceTower(col, row)) return col to row
        }
        return null
    }
}
