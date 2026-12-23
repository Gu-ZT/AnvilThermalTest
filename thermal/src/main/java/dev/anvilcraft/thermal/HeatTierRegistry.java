package dev.anvilcraft.thermal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/// 按标识符查找、按温度排序的温阶注册表。宿主可扩展 [HeatTiers#REGISTRY]，也可创建独立的表。
/// 客户端和服务端应在初始化期间登记相同的温阶，在开始结算和收发数据前调用 [#freeze()]。
public final class HeatTierRegistry {
    private final Map<Identifier, HeatTier> byId = new HashMap<>();
    private final NavigableMap<Integer, HeatTier> byOrder = new TreeMap<>();
    private final HeatTier normal;
    private boolean frozen;

    /// 建立只含普通温阶的表。普通温阶固定为最低温，不能被替换。
    ///
    /// @param normalId 普通温阶的标识符
    public HeatTierRegistry(Identifier normalId) {
        this.normal = new HeatTier(this, Objects.requireNonNull(normalId), 0);
        this.byId.put(normalId, this.normal);
        this.byOrder.put(0, this.normal);
    }

    /// 添加一个热态温阶。允许在两级之间插入新温阶，无需按温度顺序注册。
    ///
    /// @param id 包含宿主命名空间的唯一标识符
    /// @param order 未使用的正整数排序值
    /// @return 新温阶的唯一实例
    /// @throws IllegalArgumentException 标识符重复、排序值非正或已被占用时抛出
    /// @throws IllegalStateException 注册表已冻结时抛出
    public synchronized HeatTier register(Identifier id, int order) {
        if (this.frozen) {
            throw new IllegalStateException("温阶注册表已冻结，不能添加 " + id);
        }
        Objects.requireNonNull(id);
        if (this.byId.containsKey(id)) {
            throw new IllegalArgumentException("温阶标识符重复: " + id);
        }
        if (order <= 0) {
            throw new IllegalArgumentException("热态温阶的排序值必须为正: " + order);
        }
        HeatTier existing = this.byOrder.get(order);
        if (existing != null) {
            throw new IllegalArgumentException("温阶 " + id + " 的排序值 " + order + " 已被 " + existing + " 占用");
        }
        HeatTier tier = new HeatTier(this, id, order);
        this.byId.put(id, tier);
        this.byOrder.put(order, tier);
        return tier;
    }

    /// 结束注册，防止游戏运行期间温阶的相邻关系发生变化。可以重复调用。
    public synchronized void freeze() {
        this.frozen = true;
    }

    /// 取得注册表的最低温阶。
    ///
    /// @return 创建注册表时登记的普通温阶
    public HeatTier normal() {
        return this.normal;
    }

    /// 取得本表的无热量读数，适用于独立于默认注册表的材料和结算队列。
    ///
    /// @return 普通温阶且持续时间为零的读数
    public Heat none() {
        return new Heat(this.normal, 0);
    }

    /// 通过完整标识符查找温阶。
    ///
    /// @param id 温阶标识符
    /// @return 已注册温阶，未知标识符返回空值
    public Optional<HeatTier> get(Identifier id) {
        return Optional.ofNullable(this.byId.get(id));
    }

    /// 取得当前温阶的有序快照。
    ///
    /// @return 从普通到最高温的不可修改列表
    public List<HeatTier> ordered() {
        return List.copyOf(this.byOrder.values());
    }

    /// 每次向下移动一个已注册温阶，与相邻排序值的数值差无关。
    /// 材料自身的降温则使用 [HeatLevels#previous]，跳过该材料没有的形态。
    ///
    /// @param tier 起始温阶
    /// @param steps 衰减级数，`0` 表示不衰减
    /// @return 衰减后的温阶，低于普通时返回空值
    /// @throws IllegalArgumentException 级数为负或温阶来自其他表时抛出
    public Optional<HeatTier> lower(HeatTier tier, int steps) {
        this.check(tier);
        if (steps < 0) {
            throw new IllegalArgumentException("衰减级数不能为负数");
        }
        HeatTier current = tier;
        for (int step = 0; step < steps; step++) {
            var lower = this.byOrder.lowerEntry(current.order());
            if (lower == null) {
                return Optional.empty();
            }
            current = lower.getValue();
        }
        return Optional.of(current);
    }

    /// 创建仅保存标识符的编解码器。未知标识符或其他表中的温阶会产生错误，不会回退到普通温阶。
    ///
    /// @return 可用于 JSON 或 NBT 的温阶编解码器
    public Codec<HeatTier> codec() {
        return Identifier.CODEC.flatXmap(
            id -> this.get(id).map(DataResult::success).orElseGet(() -> DataResult.error(() -> "未知温阶: " + id)),
            tier -> {
                if (tier.registry() != this) {
                    return DataResult.error(() -> "温阶不属于此注册表: " + tier);
                }
                return DataResult.success(tier.id());
            }
        );
    }

    /// 创建按标识符传输温阶的网络编解码器。收发两端的注册先后顺序无需一致，未知标识符会拒绝解码。
    ///
    /// @return 此表使用的温阶网络编解码器
    public StreamCodec<ByteBuf, HeatTier> streamCodec() {
        return Identifier.STREAM_CODEC.map(
            id -> this.get(id).orElseThrow(() -> new DecoderException("未知温阶: " + id)),
            tier -> {
                this.check(tier);
                return tier.id();
            }
        );
    }

    void check(HeatTier tier) {
        if (tier.registry() != this) {
            throw new IllegalArgumentException("温阶不属于此注册表: " + tier);
        }
    }
}
