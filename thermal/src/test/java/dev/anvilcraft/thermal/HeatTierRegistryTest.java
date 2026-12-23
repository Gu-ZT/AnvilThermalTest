package dev.anvilcraft.thermal;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class HeatTierRegistryTest {
    private final HeatTierRegistry registry = new HeatTierRegistry(id("cold"));
    private final HeatTier high = this.registry.register(id("high"), 800);
    private final HeatTier low = this.registry.register(id("low"), 20);

    @Test
    void insertionChangesAttenuationButNotMaterialCooling() {
        final HeatCurve curve = HeatCurve.fixed(this.high, 20);
        final HeatLevels<String> metal = new HeatLevels<>(Map.of(this.registry.normal(), "cold", this.low, "warm", this.high, "hot"));
        HeatTier middle = this.registry.register(id("middle"), 75);
        this.registry.freeze();
        Assertions.assertEquals(List.of(this.registry.normal(), this.low, middle, this.high), this.registry.ordered());
        Assertions.assertSame(middle, this.registry.get(id("middle")).orElseThrow());
        Assertions.assertEquals(new Heat(middle, 20), curve.sample(1, 1));
        Assertions.assertEquals(new Heat(this.low, 20), curve.sample(1, 2));
        Assertions.assertEquals(this.registry.none(), curve.sample(1, 3));
        Assertions.assertEquals(this.registry.none(), curve.sample(1, Integer.MAX_VALUE));
        Assertions.assertEquals(this.registry.none(), curve.sample(0, 0));
        Assertions.assertSame(this.low, metal.previous(this.high).orElseThrow());
        Assertions.assertSame(this.high, metal.next(this.low).orElseThrow());
        Assertions.assertEquals(new Heat(this.low, 200), metal.advance(curve.sample(1, 0), this.registry.none()));
        Assertions.assertEquals(this.registry.none(), metal.apply(this.registry.none(), curve.sample(1, 1)));
    }

    @Test
    void batchUsesOwnRegistryForCoolingAndMerging() {
        var batch = new HeatingBatch(this.registry);
        batch.track(BlockPos.ZERO);
        batch.track(BlockPos.ZERO.above());
        batch.emit(BlockPos.ZERO, HeatCurve.fixed(this.low, 10), 1, 0);
        batch.emit(BlockPos.ZERO, HeatCurve.fixed(this.high, 20), 1, 0);
        batch.emit(BlockPos.ZERO, HeatCurve.fixed(this.low, 80), 1, 1);
        var result = batch.resolve();
        Assertions.assertEquals(new Heat(this.high, 30), result.get(BlockPos.ZERO));
        Assertions.assertEquals(this.registry.none(), result.get(BlockPos.ZERO.above()));
    }

    @Test
    void rejectsConflictsWithoutChangingTheTable() {
        final var initial = this.registry.ordered();
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.registry.register(id("low"), 50));
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.registry.register(id("other"), this.low.order()));
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.registry.register(id("other"), 0));
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.registry.register(id("other"), -1));
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.registry.lower(this.high, -1));
        this.registry.freeze();
        Assertions.assertThrows(IllegalStateException.class, () -> this.registry.register(id("late"), 50));
        Assertions.assertEquals(initial, this.registry.ordered());
        Assertions.assertTrue(this.registry.get(id("other")).isEmpty());
    }

    @Test
    void rejectsForeignTiersEvenWhenIdAndOrderMatch() {
        var other = new HeatTierRegistry(id("cold"));
        HeatTier foreign = other.register(this.low.id(), this.low.order());
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.low.compareTo(foreign));
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.registry.none().merge(other.none()));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new HeatLevels<>(Map.of(this.registry.normal(), "a", foreign, "b")));
        Assertions.assertThrows(IllegalArgumentException.class, () -> new HeatCurve(Map.of(1, this.registry.none(), 2, other.none())));
        var cycle = new ThermalCycle(new ThermalRules(this.registry));
        Assertions.assertThrows(IllegalArgumentException.class, () -> cycle.emit(BlockPos.ZERO, HeatCurve.fixed(foreign, 1), 1, 0));
    }

    @Test
    void codecStoresOnlyTheNamespacedIdAndRejectsUnknownEntries() {
        var codec = this.registry.codec();
        var encoded = codec.encodeStart(JsonOps.INSTANCE, this.high).getOrThrow();
        Assertions.assertEquals(new JsonPrimitive("test:high"), encoded);
        Assertions.assertSame(this.high, codec.parse(JsonOps.INSTANCE, encoded).getOrThrow());
        Assertions.assertTrue(codec.parse(JsonOps.INSTANCE, new JsonPrimitive("other:high")).isError());
        Assertions.assertTrue(codec.encodeStart(JsonOps.INSTANCE, HeatTiers.NORMAL).isError());
    }

    @Test
    void networkResolvesTheReceivingInstanceRegardlessOfRegistrationOrder() {
        var client = new HeatTierRegistry(id("cold"));
        client.register(this.low.id(), this.low.order());
        HeatTier local = client.register(this.high.id(), this.high.order());
        var buffer = Unpooled.buffer();
        try {
            this.registry.streamCodec().encode(buffer, this.high);
            Assertions.assertSame(local, client.streamCodec().decode(buffer));
            Assertions.assertFalse(buffer.isReadable());
            Identifier.STREAM_CODEC.encode(buffer, id("missing"));
            Assertions.assertThrows(DecoderException.class, () -> client.streamCodec().decode(buffer));
            Assertions.assertThrows(IllegalArgumentException.class, () -> client.streamCodec().encode(buffer, this.high));
        } finally {
            buffer.release();
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("test", path);
    }
}
