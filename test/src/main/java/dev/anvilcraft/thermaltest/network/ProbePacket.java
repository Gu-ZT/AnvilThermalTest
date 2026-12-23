package dev.anvilcraft.thermaltest.network;

import dev.anvilcraft.lib.v2.codec.StreamCodecUtil;
import dev.anvilcraft.lib.v2.network.packet.IClientboundPacket;
import dev.anvilcraft.lib.v2.network.packet.IPacket;
import dev.anvilcraft.lib.v2.network.util.BoolAndInt;
import dev.anvilcraft.thermal.Heat;
import dev.anvilcraft.thermal.HeatTier;
import dev.anvilcraft.thermaltest.AnvilThermalTest;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.NullMarked;

import java.util.Locale;

@NullMarked
/// 探针读取的服务端快照，分别携带温度、剩余时间、集热冲突标志和功率。
public record ProbePacket(HeatTier tier, int ticks, BoolAndInt output) implements IClientboundPacket {
    public static final Type<ProbePacket> TYPE = IPacket.type(Identifier.fromNamespaceAndPath(AnvilThermalTest.ID, "probe"));
    public static final StreamCodec<ByteBuf, ProbePacket> STREAM_CODEC = StreamCodec.composite(
        StreamCodecUtil.enumStreamCodec(HeatTier.class), ProbePacket::tier,
        ByteBufCodecs.VAR_INT, ProbePacket::ticks,
        BoolAndInt.STREAM_CODEC, ProbePacket::output,
        ProbePacket::new
    );

    @Override
    public Type<ProbePacket> type() {
        return TYPE;
    }

    @Override
    public void handleOnClient(Player player) {
        if (this.output.bool()) {
            player.sendOverlayMessage(Component.translatable("message.anvilthermaltest.blocked"));
            return;
        }
        Component label = Component.translatable("tier.anvilthermaltest." + this.tier.name().toLowerCase(Locale.ROOT));
        int signal = new Heat(this.tier, this.ticks).signal();
        Component message = Component.translatable("message.anvilthermaltest.probe", label, this.ticks, signal, this.output.integer());
        player.sendOverlayMessage(message);
    }
}



