package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.Feedback
import org.junit.Assert.assertEquals
import org.junit.Test

class SliderStepperTest {
    private val fired = mutableListOf<Feedback>()
    private val sent = mutableListOf<Int>()
    private val stepper = SliderStepper { fired += it }

    @Test fun aDragTicksOncePerStepNotPerPixel() {
        stepper.sync(0)
        // A drag across a 300 px slider, one pointer event per pixel, before any new value is drawn (no sync between events).
        for (x in 0..300) stepper.step(sliderValueAt(x.toFloat(), 300f, 24f, 32, rtl = false)) { sent += it }
        assertEquals(32, sent.size) // 1..32
        assertEquals((1..32).toList(), sent)
        assertEquals(List(32) { Feedback.Step }, fired)
    }

    @Test fun theSameValueNeverTicks() {
        stepper.sync(5)
        repeat(10) { stepper.step(5) { sent += it } }
        assertEquals(emptyList<Feedback>(), fired)
        stepper.step(6) { sent += it }
        repeat(10) { stepper.step(6) { sent += it } } // the value has not been drawn yet: no tick again
        assertEquals(listOf(Feedback.Step), fired)
        assertEquals(listOf(6), sent)
    }

    @Test fun aValueSetByCodeIsNoTick() {
        stepper.sync(3)
        stepper.sync(9) // Undo, or another slider moved it: the screen shows 9, nothing fired
        assertEquals(emptyList<Feedback>(), fired)
        stepper.step(9) { sent += it }
        assertEquals(emptyList<Feedback>(), fired)
        stepper.step(8) { sent += it }
        assertEquals(listOf(Feedback.Step), fired)
    }
}
