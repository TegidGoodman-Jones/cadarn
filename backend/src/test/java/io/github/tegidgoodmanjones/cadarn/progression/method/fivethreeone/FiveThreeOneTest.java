package io.github.tegidgoodmanjones.cadarn.progression.method.fivethreeone;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.tegidgoodmanjones.cadarn.progression.method.ExerciseOutcome;
import io.github.tegidgoodmanjones.cadarn.progression.method.SetTarget;
import io.github.tegidgoodmanjones.cadarn.progression.method.SlotContext;
import io.github.tegidgoodmanjones.cadarn.progression.method.TmChangeTable;
import io.github.tegidgoodmanjones.cadarn.progression.method.Week;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** Uses a TM of 100, so each load equals its percentage. */
class FiveThreeOneTest {
    private static final FiveThreeOneState TM_100 = new FiveThreeOneState(new BigDecimal("100"));
    private static final TmChangeTable TM_CHANGE = new TmChangeTable(new TreeMap<>(Map.of(
            -2, new BigDecimal("-5"),
            -1, new BigDecimal("-2"),
            0, new BigDecimal("0"),
            1, new BigDecimal("1"),
            2, new BigDecimal("2"),
            3, new BigDecimal("3"))));
    private static final SlotContext SLOT = new SlotContext(null, TM_CHANGE, new BigDecimal("2.5"));

    private final FiveThreeOne method = new FiveThreeOne();

    @Test
    void weekOneTargets() {
        assertTargets(new Week(1, false), set(1, 5, "65"), set(2, 5, "75"), amrapSet(3, 5, "85"));
    }

    @Test
    void weekTwoTargets() {
        assertTargets(new Week(2, false), set(1, 3, "70"), set(2, 3, "80"), amrapSet(3, 3, "90"));
    }

    @Test
    void weekThreeTargets() {
        assertTargets(new Week(3, false), set(1, 5, "75"), set(2, 3, "85"), amrapSet(3, 1, "95"));
    }

    @Test
    void deloadTargetsHaveNoAmrap() {
        assertTargets(new Week(4, true), set(1, 5, "40"), set(2, 5, "50"), set(3, 5, "60"));
    }

    @Test
    void fourthWorkingWeekRepeatsWeekOne() {
        assertTargets(new Week(4, false), set(1, 5, "65"), set(2, 5, "75"), amrapSet(3, 5, "85"));
    }

    @Test
    void hittingTheAmrapTargetKeepsTheTm() {
        assertTmAfter(new Week(1, false), 5, "100");
    }

    @Test
    void beatingTheAmrapTargetRaisesTheTm() {
        assertTmAfter(new Week(1, false), 6, "101");
    }

    @Test
    void missingTheAmrapTargetLowersTheTm() {
        assertTmAfter(new Week(1, false), 4, "98");
    }

    @Test
    void amrapTargetDependsOnTheWeek() {
        assertTmAfter(new Week(3, false), 2, "101");
    }

    @Test
    void deloadKeepsTheTm() {
        assertTmAfter(new Week(4, true), 2, "100");
    }

    private void assertTmAfter(Week week, int lastSetReps, String expectedTm) {
        ExerciseOutcome outcome = new ExerciseOutcome(List.of(5, 5, lastSetReps));

        assertThat(method.update(TM_100, SLOT, week, outcome).tm()).isEqualByComparingTo(expectedTm);
    }

    private void assertTargets(Week week, SetTarget... expected) {
        // Compare weights by value, because BigDecimal's equals treats 65 and 65.00 as different.
        assertThat(method.targets(TM_100, SLOT, week))
                .usingRecursiveComparison()
                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(List.of(expected));
    }

    private static SetTarget set(int setNumber, int reps, String load) {
        return new SetTarget(setNumber, reps, reps, false, new BigDecimal(load));
    }

    private static SetTarget amrapSet(int setNumber, int reps, String load) {
        return new SetTarget(setNumber, reps, reps, true, new BigDecimal(load));
    }
}
