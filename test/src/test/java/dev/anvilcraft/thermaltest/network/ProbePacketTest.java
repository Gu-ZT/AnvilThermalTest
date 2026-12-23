package dev.anvilcraft.thermaltest.network;

import dev.anvilcraft.lib.v2.network.util.BoolAndInt;
import dev.anvilcraft.thermal.HeatTiers;
import io.netty.buffer.Unpooled;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class ProbePacketTest {
    @Test
    void transfersTheTierIdAlongsideTheAnvilLibReadout() {
        var tier = HeatTiers.REGISTRY.register(Identifier.fromNamespaceAndPath("probe_test", "custom"), 470);
        var packet = new ProbePacket(tier, 777, new BoolAndInt(false, 1024));
        var buffer = Unpooled.buffer();
        try {
            ProbePacket.STREAM_CODEC.encode(buffer, packet);
            Assertions.assertEquals(tier.id(), Identifier.STREAM_CODEC.decode(buffer.duplicate()));
            Assertions.assertEquals(packet, ProbePacket.STREAM_CODEC.decode(buffer));
            Assertions.assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }
}
