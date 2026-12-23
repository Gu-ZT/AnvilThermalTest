package dev.anvilcraft.thermaltest;

import com.mojang.logging.LogUtils;
import dev.anvilcraft.thermal.Heat;
import dev.anvilcraft.thermal.HeatTiers;
import dev.anvilcraft.thermaltest.network.ProbePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayDeque;
import java.util.Objects;
import java.util.Queue;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/// 由 `runClientTest` 的 JDI 会话启动。所有命令与方块交互都从本地玩家发往集成服务端。
@Mod(value = AnvilThermalTest.ID, dist = Dist.CLIENT)
public final class ThermalClientTest {
    private static final Logger LOGGER = LogUtils.getLogger();
    // 仅由 client-test.gradle 在类准备事件和真实客户端回调断点写入。
    private static volatile boolean connected;
    private static volatile @Nullable ProbePacket probe;
    private static volatile @Nullable String rpcKey;
    private static volatile int rpcValue;
    private final Queue<ClientStep> steps = new ArrayDeque<>();
    private final CollectorCheck collector = new CollectorCheck();
    private BlockPos origin = BlockPos.ZERO;
    private int waitingTicks;
    private volatile int serverTicks;

    /// 在专用客户端加载测试步骤，不给普通运行环境注册调试命令。
    public ThermalClientTest() {
        this.when("JDI 已连接", () -> connected, ThermalClientTest::createWorld);
        this.when("进入独立创造世界", ThermalClientTest::inWorld, this::createLab);
        this.when("实验场和物品包已同步", this::hasKit, () ->
            command("item replace entity @s weapon.mainhand with anvilthermaltest:thermal_probe"));
        this.when("主手持有热能探针", () -> player().getMainHandItem().is(AnvilThermalTest.PROBE.get()), () ->
            this.use(0, 1, 3));
        this.when("客户端收到探针包", () -> probe != null, this::checkProbe);
        this.when("空手操作停机的定日镜", this::mirrorsReady, () -> this.use(2, 0, 3));
        this.when("客户端收到设备 RPC", () -> rpcKey != null, ThermalClientTest::checkReadout);
        this.when("焦点蓝热、偏离两格白炽", this::heated, () -> command("setblock ~2 ~ ~3 minecraft:air"));
        this.when("岩浆块耗尽、集热器空载", this.collector::sawIdle, () ->
            command("setblock ~10 ~ ~3 anvilthermaltest:heat_collector"));
        this.when("两个集热器互斥、焦点自然冷却至白炽", () -> this.collector.bothBlocked()
            && this.state(2, 3, 3).is(AnvilThermalTest.INCANDESCENT_TUNGSTEN), ThermalClientTest::passed);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::captureStorage);
        NeoForge.EVENT_BUS.addListener(this.collector::tick);
    }

    private void when(String condition, BooleanSupplier ready, Runnable action) {
        this.steps.add(new ClientStep(condition, ready, action));
    }

    private void tick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        if (!client.isRunning() || !client.isGameLoadFinished() || client.gui.overlay() != null) {
            return;
        }
        ClientStep step = this.steps.element();
        if (step.ready().getAsBoolean()) {
            LOGGER.info("[ThermalTest] {}", step.condition());
            this.steps.remove();
            this.waitingTicks = 0;
            step.action().run();
        } else if (++this.waitingTicks > 600) {
            LOGGER.error("[ThermalTest] 等待超时：{}，界面：{}", step.condition(), client.gui.screen());
            client.stop();
        }
    }

    private static void createWorld() {
        Minecraft client = Minecraft.getInstance();
        String name = "Thermal-" + UUID.randomUUID();
        var difficulty = new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false);
        var settings = new LevelSettings(name, GameType.CREATIVE, difficulty, true, WorldDataConfiguration.DEFAULT);
        client.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(26, false, false),
            WorldPresets::createTestWorldDimensions, new TitleScreen());
    }

    private static boolean inWorld() {
        Minecraft client = Minecraft.getInstance();
        return client.hasSingleplayerServer() && client.player != null && client.level != null && client.gameMode != null
            && client.gui.screen() == null && client.player.isCreative() && client.player.onGround();
    }

    private void createLab() {
        this.origin = player().blockPosition();
        this.collector.watch(this.origin.offset(6, 0, 3));
        command("function anvilthermaltest:demo");
    }

    private boolean hasKit() {
        var inventory = player().getInventory();
        return this.state(0, 1, 3).is(AnvilThermalTest.BLUE_HOT_TUNGSTEN)
            && inventory.contains(stack -> stack.is(AnvilThermalTest.PROBE.get()))
            && inventory.contains(stack -> stack.is(AnvilThermalTest.BLUE_HOT_TUNGSTEN.get().asItem()));
    }

    // 记录本次交互前的方块实体值，避免回包到达时服务端已进入下一次冷却结算。
    private void captureStorage(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel() instanceof ServerLevel level && event.getItemStack().is(AnvilThermalTest.PROBE.get())
            && level.getBlockEntity(event.getPos()) instanceof HotMetalEntity metal
            && metal.getBlockState().is(AnvilThermalTest.BLUE_HOT_TUNGSTEN)) {
            this.serverTicks = metal.remainingTicks();
        }
    }

    private void checkProbe() {
        ProbePacket packet = Objects.requireNonNull(probe);
        var blueHot = HeatTiers.REGISTRY.get(AnvilThermalTest.id("blue_hot")).orElseThrow();
        if (packet.tier() != blueHot || packet.ticks() != this.serverTicks || packet.ticks() <= 0 || packet.ticks() > 2400
            || packet.ticks() % Heat.PERIOD != 0 || packet.output().bool() || packet.output().integer() != 1024) {
            throw new AssertionError("蓝热钨块服务端储热 " + this.serverTicks + " 刻，探针读数错误：" + packet);
        }
        LOGGER.info("[ThermalTest] 服务端储热 {} 刻，客户端 {}", this.serverTicks, packet);
        command("item replace entity @s weapon.mainhand with minecraft:air");
        command("setblock ~2 ~ ~3 anvilthermaltest:heliostat[lit=false]{mode:4}");
        command("setblock ~2 ~1 ~3 anvilthermaltest:tungsten_block");
    }

    private boolean mirrorsReady() {
        BlockState mirror = this.state(2, 0, 3);
        return player().getMainHandItem().isEmpty() && mirror.is(AnvilThermalTest.HELIOSTAT)
            && !mirror.getValue(BlockStateProperties.LIT) && this.state(2, 1, 3).is(AnvilThermalTest.TUNGSTEN);
    }

    private static void checkReadout() {
        if (!"mirrors".equals(rpcKey) || rpcValue != 128) {
            throw new AssertionError("定日镜 RPC 读数错误：" + rpcKey + "=" + rpcValue);
        }
        LOGGER.info("[ThermalTest] RPC {}={}", rpcKey, rpcValue);
    }

    private boolean heated() {
        return this.state(2, 3, 3).is(AnvilThermalTest.BLUE_HOT_TUNGSTEN)
            && this.state(2, 1, 3).is(AnvilThermalTest.INCANDESCENT_TUNGSTEN)
            && this.state(-2, 1, 3).is(AnvilThermalTest.HEATED_TUNGSTEN);
    }

    private static LocalPlayer player() {
        return Objects.requireNonNull(Minecraft.getInstance().player);
    }

    private BlockState state(int x, int y, int z) {
        return Objects.requireNonNull(Minecraft.getInstance().level).getBlockState(this.origin.offset(x, y, z));
    }

    private static void command(String text) {
        LOGGER.info("[ThermalTest] /{}", text);
        player().connection.sendCommand(text);
    }

    private void use(int x, int y, int z) {
        BlockPos pos = this.origin.offset(x, y, z);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, -0.5), Direction.NORTH, pos, false);
        Objects.requireNonNull(Minecraft.getInstance().gameMode).useItemOn(player(), InteractionHand.MAIN_HAND, hit);
    }

    private static void passed() {
        LOGGER.info("THERMAL_CLIENT_TEST_PASS");
        Minecraft.getInstance().stop();
    }
}
