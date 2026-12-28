package com.example

import com.example.data.local.prefs.AppSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceVisibilityTest {

  @Test
  fun defaultSettingsShowAllBalances() {
    val settings = AppSettings()
    assertFalse(settings.hideBalances)
    assertFalse(settings.isAccountBalanceHidden(1L))
    assertFalse(settings.isAccountBalanceHidden(2L))
  }

  @Test
  fun individualAccountCanBeHiddenWhileTotalIsShown() {
    val settings = AppSettings(hideBalances = false, balanceVisibilityOverrides = setOf(2L))
    assertFalse(settings.isAccountBalanceHidden(1L))
    assertTrue(settings.isAccountBalanceHidden(2L))
    assertFalse(settings.isAccountBalanceHidden(3L))
  }

  @Test
  fun globalHideMasksAllAccountsIncludingNewOnes() {
    val settings = AppSettings(hideBalances = true, balanceVisibilityOverrides = emptySet())
    assertTrue(settings.isAccountBalanceHidden(1L))
    assertTrue(settings.isAccountBalanceHidden(99L))
  }

  @Test
  fun individualAccountCanBeRevealedWhileGlobalHideIsOn() {
    val settings = AppSettings(hideBalances = true, balanceVisibilityOverrides = setOf(1L))
    assertFalse(settings.isAccountBalanceHidden(1L))
    assertTrue(settings.isAccountBalanceHidden(2L))
  }
}
