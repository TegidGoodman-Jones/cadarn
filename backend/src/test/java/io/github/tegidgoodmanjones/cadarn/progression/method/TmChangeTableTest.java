package io.github.tegidgoodmanjones.cadarn.progression.method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/** Uses a made-up table, not a real program's. */
class TmChangeTableTest {
    private static final TmChangeTable TABLE = new TmChangeTable(new TreeMap<>(Map.of(
            -2, new BigDecimal("-5"),
            -1, new BigDecimal("-2"),
            0, new BigDecimal("0"),
            1, new BigDecimal("1"),
            2, new BigDecimal("2"),
            3, new BigDecimal("3"))));

    @Test
    void differenceInTheTableGivesItsRow() {
        assertThat(TABLE.percentFor(-1)).isEqualByComparingTo("-2");
    }

    @Test
    void differenceBelowTheTableGivesTheFirstRow() {
        assertThat(TABLE.percentFor(-4)).isEqualByComparingTo("-5");
    }

    @Test
    void differenceAboveTheTableGivesTheLastRow() {
        assertThat(TABLE.percentFor(5)).isEqualByComparingTo("3");
    }

    @Test
    void emptyTableIsRejected() {
        SortedMap<Integer, BigDecimal> empty = new TreeMap<>();

        assertThatThrownBy(() -> new TmChangeTable(empty)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tableWithAGapIsRejected() {
        SortedMap<Integer, BigDecimal> missingZero =
                new TreeMap<>(Map.of(-1, new BigDecimal("-2"), 1, new BigDecimal("1")));

        assertThatThrownBy(() -> new TmChangeTable(missingZero)).isInstanceOf(IllegalArgumentException.class);
    }
}
