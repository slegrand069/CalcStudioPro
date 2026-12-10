package com.example.calcstudiopro.diagnostics

import android.util.Log
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class ComposeSmokeTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun mountsAndUpdatesMinimalContent() {
        Log.i("CalcTestStep", "Mounting minimal Compose content")
        compose.setContent {
            var clicked by remember { mutableStateOf(false) }
            Button(onClick = { clicked = true }) {
                Text(if (clicked) "Updated" else "Initial")
            }
        }
        Log.i("CalcTestStep", "Minimal Compose content mounted")
        compose.onNodeWithText("Initial").assertIsDisplayed().performClick()
        compose.onNodeWithText("Updated").assertIsDisplayed()
        Log.i("CalcTestStep", "Minimal Compose interaction completed")
    }
}
