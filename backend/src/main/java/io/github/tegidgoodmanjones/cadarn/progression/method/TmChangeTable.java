package io.github.tegidgoodmanjones.cadarn.progression.method;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.SortedMap;
import java.util.TreeMap;

/** How much the TM changes, in %, for each rep the AMRAP set beat or missed its target by. Beyond the table, its end rows apply. */
public record TmChangeTable(SortedMap<Integer, BigDecimal> percentByRepDifference) {
    public TmChangeTable {
        if (percentByRepDifference.isEmpty()) {
            throw new IllegalArgumentException("TM change table is empty");
        }
        if (percentByRepDifference.lastKey() - percentByRepDifference.firstKey() + 1 > percentByRepDifference.size()) {
            throw new IllegalArgumentException("TM change table has missing rows");
        }
        percentByRepDifference = Collections.unmodifiableSortedMap(new TreeMap<>(percentByRepDifference));
    }

    /** The % change for a rep difference. */
    public BigDecimal percentFor(int repDifference) {
        int row = Math.clamp(repDifference, percentByRepDifference.firstKey(), percentByRepDifference.lastKey());
        return percentByRepDifference.get(row);
    }
}
