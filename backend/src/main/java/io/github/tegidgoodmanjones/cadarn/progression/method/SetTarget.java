package io.github.tegidgoodmanjones.cadarn.progression.method;

import java.math.BigDecimal;

/** One set a method prescribes. The load is raw and is rounded later. */
public record SetTarget(int setNumber, int repMin, int repMax, boolean amrap, BigDecimal rawLoad) {}
