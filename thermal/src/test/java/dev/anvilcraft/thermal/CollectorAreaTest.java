package dev.anvilcraft.thermal;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

class CollectorAreaTest {
    @Test
    void blocksBothSidesOfOverlapAcrossSectionBoundaries() {
        CollectorArea first = area(new BlockPos(-2, 15, 15), 2);
        CollectorArea second = area(new BlockPos(3, 20, 20), 3);
        CollectorArea third = area(new BlockPos(8, 20, 20), 2);
        CollectorArea separate = area(new BlockPos(13, 20, 20), 2);
        var expected = Set.of(first.center(), second.center(), third.center());
        Assertions.assertEquals(expected, CollectorArea.conflicts(List.of(first, second, third, separate)));
        Assertions.assertEquals(expected, CollectorArea.conflicts(List.of(separate, third, second, first)));
        Assertions.assertTrue(CollectorArea.conflicts(List.of(first, third, separate)).isEmpty());
    }

    @Test
    void onlyConsumableSourcesChangeOnTheirScheduledRound() {
        var permanent = HeatSource.constant(_ -> true, 4);
        var consumable = new HeatSource(_ -> true, 2, 40, state -> state);
        Assertions.assertFalse(permanent.convertsAt(0));
        Assertions.assertFalse(consumable.convertsAt(20));
        Assertions.assertTrue(consumable.convertsAt(40));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new HeatSource(_ -> true, 4, 21, state -> state));
    }

    private static CollectorArea area(BlockPos pos, int radius) {
        return new CollectorArea(pos, radius, 8192, _ -> Assertions.fail("冲突检测阶段不能触发集热"));
    }
}
