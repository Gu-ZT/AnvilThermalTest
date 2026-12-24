package dev.anvilcraft.thermaltest;

import dev.anvilcraft.lib.v2.rpc.IRemoteCallableValidator;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.lang.reflect.Method;

/// 设备的显示回调只接受服务端发来的结果。
public final class ClientboundValidator implements IRemoteCallableValidator {
    /// 创建客户端接收方向校验器。
    public ClientboundValidator() {
    }

    @Override
    public boolean validate(IPayloadContext context, Method method, Object[] arguments) {
        return context.flow().isClientbound();
    }
}
