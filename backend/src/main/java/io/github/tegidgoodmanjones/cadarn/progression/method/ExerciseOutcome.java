package io.github.tegidgoodmanjones.cadarn.progression.method;

import java.util.List;

/** The reps logged for each target set, in order. Missing sets are 0. */
public record ExerciseOutcome(List<Integer> repsBySet) {
    public ExerciseOutcome {
        repsBySet = List.copyOf(repsBySet);
    }
}
