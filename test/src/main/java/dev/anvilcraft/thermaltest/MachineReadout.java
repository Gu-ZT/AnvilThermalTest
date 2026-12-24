package dev.anvilcraft.thermaltest;

import dev.anvilcraft.lib.v2.rpc.RPC;
import dev.anvilcraft.lib.v2.rpc.RemoteCallable;
import dev.anvilcraft.lib.v2.rpc.RpcTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/// 只向操作机器的玩家发送一次调节结果，客户端无权提交强度或集热功率。
public final class MachineReadout {
    private MachineReadout() {
    }

    static void send(ServerPlayer player, String key, int value) {
        RPC.call(RpcTarget.player(player), MachineReadout::display, key, value);
    }

    /// 在客户端状态栏显示机器调节结果。
    ///
    /// @param key 消息翻译键后缀
    /// @param value 随消息展示的数值参数
    @RemoteCallable(validator = ClientboundValidator.class)
    public static void display(String key, int value) {
        Component text = Component.translatable("message.anvilthermaltest." + key, value);
        Minecraft.getInstance().gui.hud.setOverlayMessage(text, false);
    }
}
