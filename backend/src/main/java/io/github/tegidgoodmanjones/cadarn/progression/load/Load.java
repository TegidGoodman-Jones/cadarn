package io.github.tegidgoodmanjones.cadarn.progression.load;

import java.math.BigDecimal;

/** What the app shows for a set's load. Mirrors {@code load.type} in the API. */
public sealed interface Load {
    record Weight(BigDecimal kg) implements Load {}

    record Added(BigDecimal kg) implements Load {}

    record Bodyweight() implements Load {}

    record Assistance(BigDecimal kg) implements Load {}

    record BodyweightNeeded() implements Load {}

    record None() implements Load {}
}
