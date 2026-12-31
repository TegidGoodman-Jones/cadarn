package io.github.tegidgoodmanjones.cadarn.progression.load;

import java.math.BigDecimal;
import java.util.Optional;

/** Turns a raw total load into what's shown: rounding, bodyweight and assistance. */
public final class LoadResolver {
    private LoadResolver() {}

    /**
     * Resolves a set's raw total load into what the app shows.
     *
     * @param rawLoad      total load, bodyweight included for bodyweight-plus exercises
     * @param bodyweight   latest bodyweight, if one is recorded
     */
    public static Load resolve(
            BigDecimal rawLoad,
            LoadType type,
            BigDecimal increment,
            boolean showAssistance,
            Optional<BigDecimal> bodyweight) {
        return switch (type) {
            case EXTERNAL -> new Load.Weight(Rounding.toNearest(rawLoad, increment));
            case BODYWEIGHT_PLUS -> resolveBodyweightPlus(rawLoad, increment, showAssistance, bodyweight);
            case BODYWEIGHT_ONLY -> new Load.None();
        };
    }

    private static Load resolveBodyweightPlus(
            BigDecimal rawLoad, BigDecimal increment, boolean showAssistance, Optional<BigDecimal> bodyweight) {
        if (bodyweight.isEmpty()) {
            return new Load.BodyweightNeeded();
        }
        BigDecimal added = Rounding.toNearest(rawLoad.subtract(bodyweight.get()), increment);
        // Compare after rounding, so an added weight that rounds to 0 shows as bodyweight.
        if (added.signum() > 0) {
            return new Load.Added(added);
        }
        if (added.signum() < 0 && showAssistance) {
            return new Load.Assistance(added.negate());
        }
        return new Load.Bodyweight();
    }
}
