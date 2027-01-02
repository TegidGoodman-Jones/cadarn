package io.github.tegidgoodmanjones.cadarn.progression.method.fivethreeone;

import io.github.tegidgoodmanjones.cadarn.progression.method.ExerciseOutcome;
import io.github.tegidgoodmanjones.cadarn.progression.method.MethodId;
import io.github.tegidgoodmanjones.cadarn.progression.method.ProgressionMethod;
import io.github.tegidgoodmanjones.cadarn.progression.method.SetTarget;
import io.github.tegidgoodmanjones.cadarn.progression.method.SlotContext;
import io.github.tegidgoodmanjones.cadarn.progression.method.Week;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 5/3/1: three sets as % of the TM, cycling through weeks 1–3 with a lighter deload. The TM changes after each
 * working-week session according to the AMRAP result.
 */
public final class FiveThreeOne implements ProgressionMethod<FiveThreeOneState> {
    private record PlannedSet(int percent, int reps, boolean amrap) {}

    // Standard 5/3/1 sets, fixed by the method rather than the program.
    private static final List<List<PlannedSet>> WORKING_WEEKS = List.of(
            List.of(new PlannedSet(65, 5, false), new PlannedSet(75, 5, false), new PlannedSet(85, 5, true)),
            List.of(new PlannedSet(70, 3, false), new PlannedSet(80, 3, false), new PlannedSet(90, 3, true)),
            List.of(new PlannedSet(75, 5, false), new PlannedSet(85, 3, false), new PlannedSet(95, 1, true)));

    private static final List<PlannedSet> DELOAD =
            List.of(new PlannedSet(40, 5, false), new PlannedSet(50, 5, false), new PlannedSet(60, 5, false));

    @Override
    public MethodId id() {
        return MethodId.FIVE_THREE_ONE;
    }

    @Override
    public FiveThreeOneState initialState(BigDecimal startingWeight) {
        return new FiveThreeOneState(startingWeight);
    }

    @Override
    public List<SetTarget> targets(FiveThreeOneState state, SlotContext slot, Week week) {
        List<PlannedSet> plannedSets = plannedSetsFor(week);
        List<SetTarget> targets = new ArrayList<>();
        for (int i = 0; i < plannedSets.size(); i++) {
            PlannedSet planned = plannedSets.get(i);
            BigDecimal load =
                    state.tm().multiply(BigDecimal.valueOf(planned.percent())).movePointLeft(2);
            targets.add(new SetTarget(i + 1, planned.reps(), planned.reps(), planned.amrap(), load));
        }
        return targets;
    }

    @Override
    public FiveThreeOneState update(FiveThreeOneState state, SlotContext slot, Week week, ExerciseOutcome outcome) {
        // Deloads never change the TM.
        if (week.deload()) {
            return state;
        }
        int diff =
                outcome.repsBySet().getLast() - plannedSetsFor(week).getLast().reps();
        BigDecimal newTm = state.tm()
                .multiply(BigDecimal.valueOf(100).add(slot.tmChange().percentFor(diff)))
                .movePointLeft(2);
        return new FiveThreeOneState(newTm);
    }

    private static List<PlannedSet> plannedSetsFor(Week week) {
        return week.deload() ? DELOAD : WORKING_WEEKS.get((week.weekInMeso() - 1) % 3);
    }
}
