package dev.anvilcraft.thermal;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Map;

class HeatLevelsTest {
    private final HeatLevels<String> metal = new HeatLevels<>(Map.of(
        HeatTiers.NORMAL, "cold", HeatTiers.HEATED, "hot", HeatTiers.REDHOT, "red"
    ));

    @Test
    void promotionDiscardsOldTimeAndMatchingHeatAccumulates() {
        Heat input = new Heat(HeatTiers.REDHOT, 2);
        Heat promoted = this.metal.advance(new Heat(HeatTiers.HEATED, 800), input);
        Assertions.assertEquals(input, promoted);
        Assertions.assertEquals(new Heat(HeatTiers.REDHOT, 4), this.metal.advance(promoted, input));
    }

    @Test
    void weakInputDoesNotChargeAndUnassistedCoolingDropsOneLevel() {
        Heat stored = new Heat(HeatTiers.REDHOT, 30);
        Heat weak = new Heat(HeatTiers.HEATED, 100);
        Assertions.assertEquals(stored, this.metal.apply(stored, weak));
        Heat cooling = this.metal.advance(stored, weak);
        Assertions.assertEquals(new Heat(HeatTiers.REDHOT, 10), cooling);
        Heat lower = this.metal.advance(cooling, Heat.NONE);
        Assertions.assertEquals(new Heat(HeatTiers.HEATED, 200), lower);
        for (int step = 0; step < 10; step++) {
            lower = this.metal.advance(lower, Heat.NONE);
        }
        Assertions.assertEquals(Heat.NONE, lower);
    }

    @Test
    void sparseMaterialsOnlyUseTheirRegisteredForms() {
        HeatLevels<String> ember = new HeatLevels<>(Map.of(HeatTiers.NORMAL, "cold", HeatTiers.OVERHEATED, "blue"));
        Assertions.assertEquals(HeatTiers.OVERHEATED, ember.next(HeatTiers.NORMAL).orElseThrow());
        Assertions.assertEquals(HeatTiers.NORMAL, ember.previous(HeatTiers.OVERHEATED).orElseThrow());
        Assertions.assertEquals(Heat.NONE, ember.advance(Heat.NONE, new Heat(HeatTiers.INCANDESCENT, 800)));
        Heat charged = ember.apply(Heat.NONE, new Heat(HeatTiers.OVERHEATED, 20));
        Assertions.assertEquals("blue", ember.form(charged.tier()).orElseThrow());
        Assertions.assertEquals(Heat.NONE, ember.advance(charged, Heat.NONE));
        Assertions.assertEquals(HeatTiers.NORMAL, ember.tier("cold").orElseThrow());
        Assertions.assertTrue(ember.tier("red").isEmpty());
    }

    @Test
    void saturationMaintainsMaximumSignalUntilHeatingStops() {
        Heat input = new Heat(HeatTiers.REDHOT, Integer.MAX_VALUE);
        Heat charged = this.metal.apply(Heat.NONE, input.merge(input));
        Assertions.assertEquals(15, this.metal.advance(charged, input).signal());
        Assertions.assertEquals(14, this.metal.advance(charged, Heat.NONE).signal());
        Heat low = this.metal.apply(Heat.NONE, new Heat(HeatTiers.HEATED, 1));
        Assertions.assertEquals(1, low.signal());
        Assertions.assertEquals(0, this.metal.advance(low, Heat.NONE).signal());
    }

    @Test
    void rejectsAmbiguousMaterialsAndNegativeTime() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> new HeatLevels<>(Map.of(HeatTiers.NORMAL, "cold")));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new HeatLevels<>(Map.of(
            HeatTiers.NORMAL, "metal", HeatTiers.REDHOT, "metal"
        )));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new Heat(HeatTiers.HEATED, -1));
    }
}
