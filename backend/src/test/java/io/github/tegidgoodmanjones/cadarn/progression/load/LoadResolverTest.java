package io.github.tegidgoodmanjones.cadarn.progression.load;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** One test per row of backend design §4.5. Increment 2.5 kg, bodyweight 80 kg. */
class LoadResolverTest {
    private static final BigDecimal INCREMENT = new BigDecimal("2.5");
    private static final Optional<BigDecimal> BODYWEIGHT = Optional.of(new BigDecimal("80"));

    @Test
    void externalLoadIsRounded() {
        Load load = resolve("101.2", LoadType.EXTERNAL, false, BODYWEIGHT);

        assertThat(load)
                .isInstanceOfSatisfying(
                        Load.Weight.class, weight -> assertThat(weight.kg()).isEqualByComparingTo("100.0"));
    }

    @Test
    void bodyweightPlusAboveBodyweightShowsAddedWeight() {
        Load load = resolve("95", LoadType.BODYWEIGHT_PLUS, false, BODYWEIGHT);

        assertThat(load)
                .isInstanceOfSatisfying(
                        Load.Added.class, added -> assertThat(added.kg()).isEqualByComparingTo("15.0"));
    }

    @Test
    void addedWeightThatRoundsToZeroShowsBodyweight() {
        Load load = resolve("81", LoadType.BODYWEIGHT_PLUS, false, BODYWEIGHT);

        assertThat(load).isInstanceOf(Load.Bodyweight.class);
    }

    @Test
    void belowBodyweightShowsAssistanceWhenChosen() {
        Load load = resolve("72.5", LoadType.BODYWEIGHT_PLUS, true, BODYWEIGHT);

        assertThat(load)
                .isInstanceOfSatisfying(
                        Load.Assistance.class,
                        assistance -> assertThat(assistance.kg()).isEqualByComparingTo("7.5"));
    }

    @Test
    void belowBodyweightShowsBodyweightWithoutAssistance() {
        Load load = resolve("72.5", LoadType.BODYWEIGHT_PLUS, false, BODYWEIGHT);

        assertThat(load).isInstanceOf(Load.Bodyweight.class);
    }

    @Test
    void bodyweightPlusWithoutBodyweightAsksForIt() {
        Load load = resolve("95", LoadType.BODYWEIGHT_PLUS, false, Optional.empty());

        assertThat(load).isInstanceOf(Load.BodyweightNeeded.class);
    }

    @Test
    void bodyweightOnlyHasNoLoad() {
        Load load = resolve("0", LoadType.BODYWEIGHT_ONLY, false, BODYWEIGHT);

        assertThat(load).isInstanceOf(Load.None.class);
    }

    private static Load resolve(
            String rawLoad, LoadType type, boolean showAssistance, Optional<BigDecimal> bodyweight) {
        return LoadResolver.resolve(new BigDecimal(rawLoad), type, INCREMENT, showAssistance, bodyweight);
    }
}
