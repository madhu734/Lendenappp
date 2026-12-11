package com.example

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.example.data.Entry
import com.example.data.serverTimestamp
import com.example.data.LedgerUiState
import com.example.ui.EntryEditor
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class EntryEditorTest {
    @get:Rule val compose = createComposeRule()

    @Test fun editAndConfirmDeleteOnContactEntry() {
        val entry = Entry("test", 12.0, "Gave", "Bus fare", serverTimestamp("2026-01-05 18:02:00.000Z"), "contact", "Cash")
        var saved: Entry? = null
        var deletions = 0
        compose.setContent {
            MyApplicationTheme {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                    androidx.compose.material3.Text("Journal")
                    EntryEditor(entry, LedgerUiState(), {}, { saved = it }, { deletions++ })
                }
            }
        }
        compose.onNodeWithText("12.0").performTextReplacement("15.50")
        compose.onNodeWithText("Save").performClick()
        compose.runOnIdle { assertEquals(entry.copy(amount = 15.5), saved) }
        compose.onNodeWithText("Delete entry").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(0, deletions) }
        compose.onNodeWithText("15.50").assertExists()
        compose.onNodeWithText("Delete entry").performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.runOnIdle { assertEquals(1, deletions) }
    }
}
