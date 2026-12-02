// SPDX-FileCopyrightText: 2026 AcideFluorhydrique
// SPDX-License-Identifier: GPL-3.0-or-later

package io.github.acidefluorhydrique.carrot

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.max

/**
 * 獨立重寫的 HEAD（無限升級之前）公式。第 1–3 級的所有數值必須與這裡逐一相同，
 * 否則代表平衡被無意間改動。
 */
class TowerOriginalFormulaTest {

    private val map = GameMap()

    private fun tower(type: TowerType, level: Int) = Tower(0, 0, type, map).also { it.level = level }

    private fun refDamage(type: TowerType, l: Int): Int = when (type) {
        TowerType.ARROW -> 3 + l * 3
        TowerType.ICE -> 1 + l
        TowerType.BOMB -> 4 + l * 5
        TowerType.MOON -> 1
        TowerType.POISON -> 1 + l
        TowerType.ROCKET -> 8 + l * 7
        TowerType.LIGHT -> 3 + l * 3
        TowerType.SUN -> 2 + l * 2
    }

    private fun refInterval(type: TowerType, l: Int): Int = when (type) {
        TowerType.ARROW -> max(18, 40 - l * 6)
        TowerType.ICE -> max(24, 55 - l * 8)
        TowerType.BOMB -> max(44, 85 - l * 10)
        TowerType.MOON -> max(46, 70 - l * 6)
        TowerType.POISON -> max(40, 72 - l * 8)
        TowerType.ROCKET -> max(70, 120 - l * 13)
        TowerType.LIGHT -> max(30, 62 - l * 9)
        TowerType.SUN -> max(40, 66 - l * 7)
    }

    /** HEAD 原式：浮點相乘、除以 5、截斷、再乘 5。 */
    private fun refUpgradeCost(type: TowerType, l: Int): Int =
        ((type.baseCost * 1.15f * l) / 5f).toInt() * 5

    private fun refRange(type: TowerType, l: Int): Float = when (type) {
        TowerType.ARROW -> 2.4f + l * 0.3f
        TowerType.ICE -> 2.0f + l * 0.3f
        TowerType.BOMB -> 1.9f + l * 0.3f
        TowerType.MOON -> 2.7f + l * 0.35f
        TowerType.POISON -> 2.0f + l * 0.25f
        TowerType.ROCKET -> 3.2f + l * 0.4f
        TowerType.LIGHT -> 2.5f + l * 0.35f
        TowerType.SUN -> 2.7f + l * 0.35f
    }

    @Test
    fun levelsOneToThreeMatchOriginalFormulasForEveryType() {
        for (type in TowerType.values()) {
            for (l in 1..3) {
                val t = tower(type, l)
                assertEquals("$type L$l damage", refDamage(type, l), t.damage)
                assertEquals("$type L$l interval", refInterval(type, l), t.attackInterval)
                assertEquals("$type L$l upgradeCost", refUpgradeCost(type, l), t.upgradeCost)
                assertEquals("$type L$l range", refRange(type, l), t.rangeCells, 1e-6f)
                assertEquals("$type L$l splash", 1.2f + l * 0.2f, t.splashCells, 1e-6f)
                assertEquals("$type L$l poisonDamage", 1 + l, t.poisonDamage)
                assertEquals("$type L$l poisonDuration", 150 + l * 40, t.poisonDuration)
                assertEquals("$type L$l chain", 1 + l, t.chainTargets)
                assertEquals("$type L$l ice slow", 0.62f - l * 0.08f, t.slowFactor, 1e-6f)
                assertEquals("$type L$l ice slowDur", 60 + l * 20, t.slowDuration)
                assertEquals("$type L$l moon slow", 0.86f - l * 0.06f, t.auraSlowFactor, 1e-6f)
                assertEquals("$type L$l moon slowDur", 70 + l * 20, t.auraSlowDuration)
            }
        }
    }

    @Test
    fun originalUpgradeCostTableIsUnchanged() {
        // 逐格列出 HEAD 的升級價，避免只測公式而漏掉型別的基礎價被改動
        assertEquals(listOf(55, 115, 170), (1..3).map { refUpgradeCost(TowerType.ARROW, it) })
        assertEquals(listOf(65, 135, 205), (1..3).map { refUpgradeCost(TowerType.ICE, it) })
        assertEquals(listOf(95, 195, 290), (1..3).map { refUpgradeCost(TowerType.BOMB, it) })
        assertEquals(listOf(85, 170, 255), (1..3).map { refUpgradeCost(TowerType.MOON, it) })
        assertEquals(listOf(105, 215, 325), (1..3).map { refUpgradeCost(TowerType.POISON, it) })
        assertEquals(listOf(135, 275, 410), (1..3).map { refUpgradeCost(TowerType.ROCKET, it) })
        assertEquals(listOf(145, 295, 445), (1..3).map { refUpgradeCost(TowerType.LIGHT, it) })
        assertEquals(listOf(125, 250, 375), (1..3).map { refUpgradeCost(TowerType.SUN, it) })
    }
}
