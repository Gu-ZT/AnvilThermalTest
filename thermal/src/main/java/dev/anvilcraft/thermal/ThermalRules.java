package dev.anvilcraft.thermal;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/// 由宿主填充的材料和集热规则表。注册完成后可以跨维度读取，表中不保存世界或方块实体。
public final class ThermalRules {
    private final HeatTierRegistry registry;
    private final Map<Identifier, HeatLevels<Block>> materials = new HashMap<>();
    private final Map<Block, HeatStage> stages = new HashMap<>();
    private final Map<Predicate<BlockState>, HeatStage> aliases = new LinkedHashMap<>();
    private final List<HeatSource> sources = new ArrayList<>();

    /// 使用默认温阶注册表创建空规则表。
    public ThermalRules() {
        this(HeatTiers.REGISTRY);
    }

    /// 创建空规则表。所有具体方块应在注册完成后由宿主提供。
    ///
    /// @param registry 材料和热源使用的温阶注册表
    public ThermalRules(HeatTierRegistry registry) {
        this.registry = Objects.requireNonNull(registry);
    }

    /// 返回规则表使用的温阶注册表。
    ///
    /// @return 温阶注册表
    public HeatTierRegistry registry() {
        return this.registry;
    }

    /// 注册一种材料。热态方块必须提供实现 [HeatStorage] 的方块实体，普通形态可以使用原版方块。
    ///
    /// @param id 材料的唯一标识
    /// @param forms 该材料的各级方块
    /// @throws IllegalArgumentException 标识或方块重复、形态缺失或热态方块无法提供实体时抛出
    public void registerMaterial(Identifier id, Map<HeatTier, Block> forms) {
        Objects.requireNonNull(id);
        if (this.materials.containsKey(id)) {
            throw new IllegalArgumentException("材料标识重复: " + id);
        }
        HeatLevels<Block> levels = new HeatLevels<>(forms);
        forms.forEach((tier, block) -> {
            this.registry.check(tier);
            if (this.stages.containsKey(block)) {
                throw new IllegalArgumentException("方块已登记到另一种材料: " + block);
            }
            if (!tier.isNormal() && !(block instanceof EntityBlock)) {
                throw new IllegalArgumentException("热态方块需要方块实体: " + block);
            }
        });
        this.materials.put(id, levels);
        forms.forEach((tier, block) -> this.stages.put(block, new HeatStage(levels, tier)));
    }

    /// 查询指定热态方块降一级后的标准形态。
    ///
    /// @param form 当前方块
    /// @return 该材料登记的下一低温形态，未登记或已是普通形态时返回空值
    public Optional<Block> previous(Block form) {
        HeatStage stage = this.stages.get(form);
        if (stage == null) {
            return Optional.empty();
        }
        return stage.levels().previous(stage.tier()).flatMap(stage.levels()::form);
    }

    /// 将标签或其他状态条件映射到已注册形态。精确方块匹配优先，多个条件命中时选最先注册的条件。
    ///
    /// @param matches 额外的匹配条件
    /// @param form 该条件对应的标准形态
    public void registerAlias(Predicate<BlockState> matches, Block form) {
        HeatStage stage = this.stages.get(form);
        if (stage == null) {
            throw new IllegalArgumentException("尚未登记标准形态: " + form);
        }
        this.aliases.put(Objects.requireNonNull(matches), stage);
    }

    /// 按材料标识查询温阶表，供配方、放置或掉落逻辑选择形态。
    ///
    /// @param id 材料标识
    /// @return 已注册的温阶表，未知材料返回空值
    public Optional<HeatLevels<Block>> material(Identifier id) {
        return Optional.ofNullable(this.materials.get(id));
    }

    /// 追加一条集热规则，同一方块只使用匹配到的第一条规则。
    ///
    /// @param source 永久或可消耗热源
    public void registerSource(HeatSource source) {
        this.sources.add(Objects.requireNonNull(source));
    }

    /// 查询当前状态的集热功率，不改变世界。
    ///
    /// @param state 待读取的方块状态
    /// @return 单轮功率，不可集热时为 `0`
    public int power(BlockState state) {
        HeatSource source = this.source(state);
        if (source == null) {
            return 0;
        }
        return source.power();
    }

    @Nullable HeatSource source(BlockState state) {
        for (HeatSource source : this.sources) {
            if (source.matches().test(state)) {
                return source;
            }
        }
        return null;
    }

    /// 读取已加载位置的温度和时间。普通材料返回该材料的无热量读数，未加载或非材料方块返回空值。
    ///
    /// @param level 目标维度
    /// @param pos 方块坐标
    /// @return 当前储热读数
    public Optional<Heat> read(ServerLevel level, BlockPos pos) {
        return this.stage(level, pos).map(stage -> stage.read(level, pos));
    }

    /// 直接施加一次热脉冲，独立于周期性加热。可用于物品、配方和实体触发的瞬时加热。
    ///
    /// @param level 目标维度
    /// @param pos 方块坐标
    /// @param input 本次提供的热量
    public void pulse(ServerLevel level, BlockPos pos, Heat input) {
        this.stage(level, pos).ifPresent(stage -> {
            Heat current = stage.read(level, pos);
            Heat next = stage.levels().apply(current, input);
            if (!next.equals(current)) {
                stage.write(level, pos, next);
            }
        });
    }

    void advance(ServerLevel level, BlockPos pos, Heat input) {
        this.stage(level, pos).ifPresent(stage -> {
            Heat current = stage.read(level, pos);
            Heat next = stage.levels().advance(current, input);
            if (!next.equals(current)) {
                stage.write(level, pos, next);
            }
        });
    }

    private Optional<HeatStage> stage(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return Optional.empty();
        }
        BlockState state = level.getBlockState(pos);
        HeatStage exact = this.stages.get(state.getBlock());
        if (exact != null) {
            return Optional.of(exact);
        }
        for (var alias : this.aliases.entrySet()) {
            if (alias.getKey().test(state)) {
                return Optional.of(alias.getValue());
            }
        }
        return Optional.empty();
    }
}
