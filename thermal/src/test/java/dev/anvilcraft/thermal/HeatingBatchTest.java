package dev.anvilcraft.thermal;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Map;

class HeatingBatchTest {
    private final HeatCurve mirrors = new HeatCurve(Map.of(
        4, new Heat(HeatTier.HEATED, 80),
        12, new Heat(HeatTier.REDHOT, 80),
        32, new Heat(HeatTier.GLOWING, 80)
    ));

    @Test
    void combinesStrengthBeforeAttenuation() {
        HeatingBatch batch = new HeatingBatch();
        batch.emit(BlockPos.ZERO, this.mirrors, 7, 1);
        batch.emit(BlockPos.ZERO, this.mirrors, 5, 1);
        batch.emit(BlockPos.ZERO, this.mirrors, 3, 0);
        batch.emit(BlockPos.ZERO, this.mirrors, 32, 4);
        Assertions.assertEquals(new Heat(HeatTier.HEATED, 80), batch.resolve().get(BlockPos.ZERO));
    }

    @Test
    void mergesDifferentCurvesOnlyAfterSampling() {
        HeatingBatch batch = new HeatingBatch();
        BlockPos target = new BlockPos(1, 2, 3);
        batch.emit(target, HeatCurve.fixed(HeatTier.HEATED, 2), 30, 0);
        batch.emit(target, this.mirrors, 12, 0);
        batch.emit(target, this.mirrors, 12, 1);
        batch.track(target);
        Assertions.assertEquals(new Heat(HeatTier.REDHOT, 162), batch.resolve().get(target));
        batch.track(target);
        Assertions.assertEquals(Map.of(target, Heat.NONE), batch.resolve());
        Assertions.assertTrue(batch.resolve().isEmpty());
    }

    @Test
    void snapshotsMutablePositionsAndKeepsTargetsIsolated() {
        HeatingBatch batch = new HeatingBatch();
        var cursor = new BlockPos.MutableBlockPos(0, 0, 0);
        batch.emit(cursor, this.mirrors, 11, 0);
        cursor.set(0, 1, 0);
        batch.emit(cursor, this.mirrors, 1, 0);
        var result = batch.resolve();
        Assertions.assertEquals(new Heat(HeatTier.HEATED, 80), result.get(BlockPos.ZERO));
        Assertions.assertEquals(Heat.NONE, result.get(BlockPos.ZERO.above()));
    }

    @Test
    void rejectsInvalidCurveInputs() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> new HeatCurve(Map.of(0, Heat.NONE)));
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.mirrors.sample(1, -1));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new HeatingBatch().emit(BlockPos.ZERO, this.mirrors, -1, 0));
    }
}
