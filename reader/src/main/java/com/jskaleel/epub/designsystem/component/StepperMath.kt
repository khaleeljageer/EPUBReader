package com.jskaleel.epub.designsystem.component

import androidx.compose.runtime.Immutable
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToLong

/** Range and step of a [SettingStepper]. Values are snapped to `min + n * step`. */
@Immutable
internal data class StepperSpec(val min: Double, val max: Double, val step: Double) {
    init {
        require(step > 0) { "step must be positive" }
        require(max >= min) { "max must be >= min" }
    }

    /** Decimal places implied by [step]: 1 → 0, 0.1 → 1, 0.25 → 2. */
    val decimals: Int = BigDecimal.valueOf(step).stripTrailingZeros().scale().coerceAtLeast(0)
}

/** Pure stepping logic, kept apart from the composable so it can be unit-tested. */
internal object StepperMath {
    private const val EPSILON = 1e-9

    /** Snaps [value] onto the step grid, clamps it to the range and removes float drift (1.6000000001 → 1.6). */
    fun snap(value: Double, spec: StepperSpec): Double {
        val steps = ((value - spec.min) / spec.step).roundToLong()
        val onGrid = (spec.min + steps * spec.step).coerceIn(spec.min, spec.max)
        return BigDecimal.valueOf(onGrid).setScale(spec.decimals, RoundingMode.HALF_UP).toDouble()
    }

    fun increment(value: Double, spec: StepperSpec): Double = snap(value + spec.step, spec)

    fun decrement(value: Double, spec: StepperSpec): Double = snap(value - spec.step, spec)

    fun canIncrement(value: Double, spec: StepperSpec): Boolean = value < spec.max - EPSILON

    fun canDecrement(value: Double, spec: StepperSpec): Boolean = value > spec.min + EPSILON
}
