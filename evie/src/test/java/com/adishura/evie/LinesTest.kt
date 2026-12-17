package com.adishura.evie

import org.junit.Assert.assertEquals
import org.junit.Test

/** What Evie says at start-up, on connection changes and on low power. */
class LinesTest {
    @Test fun greetsByTimeOfDay() {
        assertEquals("Good morning, sir.", Lines.greeting(8, "sir"))
        assertEquals("Good afternoon, sir.", Lines.greeting(14, "sir"))
        assertEquals("Good evening, ma'am.", Lines.greeting(19, "ma'am"))
        assertEquals("Good evening, sir. Working late, I see.", Lines.greeting(23, "sir"))
        assertEquals("Good evening, sir. Working late, I see.", Lines.greeting(3, "sir"))
    }

    @Test fun busyNamesTheOtherRemote() =
        assertEquals("Aelina is connected to Veronica, sir. I'll wait until Veronica disconnects.", Lines.busy("Veronica", "sir"))

    @Test fun powerLevel() {
        assertEquals("Power level is 82 percent.", Lines.power(82, false))
        assertEquals("Power level is 82 percent, and charging.", Lines.power(82, true))
    }

    @Test fun connectionLines() {
        assertEquals("Initiating and establishing connection, sir.", Lines.connecting("sir"))
        assertEquals("Connection established, sir. Aelina is online.", Lines.established("sir"))
        assertEquals("Connection lost, sir.", Lines.lost("sir"))
    }

    @Test fun lowPowerWarnings() {
        assertEquals(listOf(20, 10), Lines.WARN_AT)
        assertEquals("Power at 19 percent, sir.", Lines.lowPower(19, "sir"))
        assertEquals("Power at 9 percent, sir. Please charge me soon.", Lines.lowPower(9, "sir"))
    }
}
