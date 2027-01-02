package io.github.tegidgoodmanjones.cadarn.progression.method;

/** How many sets to do, and the rep range for each. */
public record RepScheme(int sets, int repMin, int repMax) {
    public RepScheme {
        if (sets < 1) {
            throw new IllegalArgumentException("sets must be at least 1, got " + sets);
        }
        if (repMin < 1 || repMax < repMin) {
            throw new IllegalArgumentException("reps must satisfy 1 <= repMin <= repMax, got " + repMin + "-" + repMax);
        }
    }
}
