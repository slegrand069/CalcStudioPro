package com.example.calcstudiopro.diagnostics

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InstrumentationSmokeTest {
    @Test
    fun runnerWithoutUi() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        assertEquals("com.example.calcstudiopro", instrumentation.targetContext.packageName)
        Log.i("CalcTestStep", "Runner initialized without UI")
    }

    @Test
    fun launchesEmptyComponentActivity() {
        Log.i("CalcTestStep", "Launching empty ComponentActivity")
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            Log.i("CalcTestStep", "Empty ComponentActivity resumed")
        }
        Log.i("CalcTestStep", "Empty ComponentActivity closed")
    }
}
