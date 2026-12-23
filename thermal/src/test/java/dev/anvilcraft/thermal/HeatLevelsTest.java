package dev.anvilcraft.thermal;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Map;

class HeatLevelsTest {
    private final HeatLevels<String> metal = new HeatLevels<>(Map.of(
        HeatTier.NORMAL, "cold", HeatTier.HEATED, "hot", HeatTier.REDHOT, "red"
    ));

    @Test
    void promotionDiscardsOldTimeAndMatchingHeatAccumulates() {
        Heat input = new Heat(HeatTier.REDHOT, 2);
        Heat promoted = this.metal.advance(new Heat(HeatTier.HEATED, 800), input);
        Assertions.assertEquals(input, promoted);
        Assertions.assertEquals(new Heat(HeatTier.REDHOT, 4), this.metal.advance(promoted, input));
    }

    @Test
    void weakInputDoesNotChargeAndUnassistedCoolingDropsOneLevel() {
        Heat stored = new Heat(HeatTier.REDHOT, 30);
        Heat weak = new Heat(HeatTier.HEATED, 100);
        Assertions.assertEquals(stored, this.metal.apply(stored, weak));
        Heat cooling = this.metal.advance(stored, weak);
        Assertions.assertEquals(new Heat(HeatTier.REDHOT, 10), cooling);
        Heat lower = this.metal.advance(cooling, Heat.NONE);
        Assertions.assertEquals(new Heat(HeatTier.HEATED, 200), lower);
        for (int step = 0; step < 10; step++) {
            lower = this.metal.advance(lower, Heat.NONE);
        }
        Assertions.assertEquals(Heat.NONE, lower);
    }

    @Test
    void sparseMaterialsOnlyUseTheirRegisteredForms() {
        HeatLevels<String> ember = new HeatLevels<>(Map.of(HeatTier.NORMAL, "cold", HeatTier.OVERHEATED, "blue"));
        Assertions.assertEquals(HeatTier.OVERHEATED, ember.next(HeatTier.NORMAL).orElseThrow());
        Assertions.assertEquals(HeatTier.NORMAL, ember.previous(HeatTier.OVERHEATED).orElseThrow());
        Assertions.assertEquals(Heat.NONE, ember.advance(Heat.NONE, new Heat(HeatTier.INCANDESCENT, 800)));
        Heat charged = ember.apply(Heat.NONE, new Heat(HeatTier.OVERHEATED, 20));
        Assertions.assertEquals("blue", ember.form(charged.tier()).orElseThrow());
        Assertions.assertEquals(Heat.NONE, ember.advance(charged, Heat.NONE));
        Assertions.assertEquals(HeatTier.NORMAL, ember.tier("cold").orElseThrow());
        Assertions.assertTrue(ember.tier("red").isEmpty());
    }

    @Test
    void saturationMaintainsMaximumSignalUntilHeatingStops() {
        Heat input = new Heat(HeatTier.REDHOT, Integer.MAX_VALUE);
        Heat charged = this.metal.apply(Heat.NONE, input.merge(input));
        Assertions.assertEquals(15, this.metal.advance(charged, input).signal());
        Assertions.assertEquals(14, this.metal.advance(charged, Heat.NONE).signal());
        Heat low = this.metal.apply(Heat.NONE, new Heat(HeatTier.HEATED, 1));
        Assertions.assertEquals(1, low.signal());
        Assertions.assertEquals(0, this.metal.advance(low, Heat.NONE).signal());
    }

    @Test
    void rejectsAmbiguousMaterialsAndNegativeTime() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> new HeatLevels<>(Map.of(HeatTier.NORMAL, "cold")));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new HeatLevels<>(Map.of(
            HeatTier.NORMAL, "metal", HeatTier.REDHOT, "metal"
        )));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new Heat(HeatTier.HEATED, -1));
    }
}
