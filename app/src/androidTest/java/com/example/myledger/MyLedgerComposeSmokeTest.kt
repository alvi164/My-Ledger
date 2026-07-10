package com.example.myledger

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import com.example.myledger.core.design.MyLedgerTheme
import com.example.myledger.domain.model.ThemeMode
import org.junit.Rule
import org.junit.Test

class MyLedgerComposeSmokeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun themeRendersContent() {
        composeRule.setContent {
            MyLedgerTheme(themeMode = ThemeMode.LIGHT) {
                Text("My Ledger")
            }
        }

        composeRule.onNodeWithText("My Ledger").assertIsDisplayed()
    }
}
