package io.github.tegidgoodmanjones.cadarn.progression.load;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RoundingTest {
    @ParameterizedTest
    @CsvSource({"101.2, 2.5, 100.0", "101.25, 2.5, 102.5", "63.7, 2, 64", "63, 2, 64", "0, 2.5, 0.0"})
    void roundsToNearest(BigDecimal value, BigDecimal increment, BigDecimal expected) {
        assertThat(Rounding.toNearest(value, increment)).isEqualByComparingTo(expected);
    }
}
