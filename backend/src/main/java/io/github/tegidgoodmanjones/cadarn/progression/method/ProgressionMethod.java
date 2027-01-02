package io.github.tegidgoodmanjones.cadarn.progression.method;

import java.math.BigDecimal;
import java.util.List;

/**
 * A progression method. Pure: the same state and outcome always give the same result. A new method is a new class plus
 * a registry entry.
 */
public interface ProgressionMethod<S extends MethodState> {
    /** The ID this method is registered under. */
    MethodId id();

    /** The state before any sessions are logged. */
    S initialState(BigDecimal startingWeight);

    /** The sets to do in the given week, with raw loads. */
    List<SetTarget> targets(S state, SlotContext slot, Week week);

    /** The state after a session with the given outcome. */
    S update(S state, SlotContext slot, Week week, ExerciseOutcome outcome);
}
