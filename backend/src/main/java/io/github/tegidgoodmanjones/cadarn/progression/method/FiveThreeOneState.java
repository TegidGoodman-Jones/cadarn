package io.github.tegidgoodmanjones.cadarn.progression.method;

import java.math.BigDecimal;

/** The current training max (TM), unrounded. */
public record FiveThreeOneState(BigDecimal tm) implements MethodState {}
