package io.github.tegidgoodmanjones.cadarn.progression.load;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Rounding of displayed weights. */
public final class Rounding {
    private Rounding() {}

    /** Rounds a raw weight to the nearest increment, halves up. Only load resolution rounds; methods keep raw values. */
    public static BigDecimal toNearest(BigDecimal value, BigDecimal increment) {
        return value.divide(increment, 0, RoundingMode.HALF_UP).multiply(increment);
    }
}
