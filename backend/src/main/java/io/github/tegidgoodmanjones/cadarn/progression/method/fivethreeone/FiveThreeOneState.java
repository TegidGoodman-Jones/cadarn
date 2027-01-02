package io.github.tegidgoodmanjones.cadarn.progression.method.fivethreeone;

import io.github.tegidgoodmanjones.cadarn.progression.method.MethodState;
import java.math.BigDecimal;

/** The current training max (TM), unrounded. */
public record FiveThreeOneState(BigDecimal tm) implements MethodState {}
