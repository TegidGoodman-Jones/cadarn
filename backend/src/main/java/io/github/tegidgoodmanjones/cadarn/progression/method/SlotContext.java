package io.github.tegidgoodmanjones.cadarn.progression.method;

import java.math.BigDecimal;

/** What a method needs to know about its slot. The rep scheme is null for methods that fix their own sets. */
public record SlotContext(RepScheme repScheme, TmChangeTable tmChange, BigDecimal increment) {}
