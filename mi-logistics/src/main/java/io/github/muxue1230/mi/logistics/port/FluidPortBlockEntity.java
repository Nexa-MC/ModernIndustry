package io.github.muxue1230.mi.logistics.port;

import io.github.muxue1230.mi.api.port.PortRateLimit;
import io.github.muxue1230.mi.api.unit.Temperature;
import io.github.muxue1230.mi.core.config.MiServerConfig;
import io.github.muxue1230.mi.logistics.MiLogistics;
import io.github.muxue1230.mi.api.fluid.TemperedFluid;
import io.github.muxue1230.mi.logistics.fluid.TemperedTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 流体口：单种流体的带温储罐，液体与气体共用（多方块框架 6.1）。
 * 外部（管道、其他模组）只能向进料口注入、从出料口抽出，且只在成型时。
 */
public class FluidPortBlockEntity extends PortBlockEntity implements io.github.muxue1230.mi.api.port.FluidEndpoint {
    public static final long CAPACITY = 16_000;
    private final TemperedTank tank = new TemperedTank(CAPACITY);

    public FluidPortBlockEntity(BlockPos pos, BlockState state) {
        super(MiLogistics.FLUID_PORT_BLOCK_ENTITY.get(), pos, state);
        tank.setOnChange(this::setChanged);
    }

    /** 设施逻辑直接读写的储罐（不检查方向与成型）。 */
    @Override
    protected void writePortGui(io.github.muxue1230.mi.core.gui.GuiWriter out) {
        out.fluid(getBlockState().getBlock().getName(), tank.fluid(), tank.amount(), tank.capacity(), tank.temperature(),
                tank.content().pressure());
    }

    public TemperedTank tank() {
        return tank;
    }

    @Override
    public PortRateLimit rateLimit() {
        return PortRateLimit.perTick(MiServerConfig.portFluidPerTick);
    }

    /** 外部注入：只有已成型的进料口接受，受端口限速约束。 */
    public long fillExternal(TemperedFluid fluid, boolean simulate) {
        if (!isInput() || !isFormed() || fluid.isEmpty()) return 0;
        long can = tank.fill(fluid, true);
        if (can <= 0) return 0;
        long allowed = throttle(can, simulate);
        if (allowed <= 0 || simulate) return allowed;
        long n = tank.fill(fluid.withAmount(allowed), false);
        if (n > 0) wake();
        return n;
    }

    /** 外部抽取：只有已成型的出料口允许，受端口限速约束。 */
    public TemperedFluid drainExternal(long amount, boolean simulate) {
        if (!isOutput() || !isFormed() || tank.isEmpty()) return TemperedFluid.EMPTY;
        long allowed = throttle(Math.min(amount, tank.amount()), simulate);
        return allowed <= 0 ? TemperedFluid.EMPTY : tank.drain(null, allowed, simulate);
    }

    @Override
    public TemperedFluid offer() {
        return isOutput() && isFormed() ? tank.content() : TemperedFluid.EMPTY;
    }

    @Override
    public TemperedFluid take(long amount) {
        return drainExternal(amount, false);
    }

    @Override
    public long receive(TemperedFluid fluid, boolean simulate) {
        return fillExternal(fluid, simulate);
    }

    /** 装着气体时，背压就是罐里气体的压力；液体按常压。 */
    @Override
    public long backPressure() {
        TemperedFluid c = tank.content();
        if (c.isEmpty() || !io.github.muxue1230.mi.logistics.fluid.FluidPropertiesManager.INSTANCE.get(c.fluid()).gaseous()) {
            return io.github.muxue1230.mi.api.unit.Units.ATMOSPHERE_PA;
        }
        return Math.max(io.github.muxue1230.mi.api.unit.Units.ATMOSPHERE_PA, c.pressure());
    }

    @Override
    public boolean isEmpty() {
        return tank.isEmpty();
    }

    @Override
    public Component describe() {
        Component head = Component.translatable("mi.port.fluid." + role().getSerializedName()).append(" · ")
                .append(PortBlock.formedText(isFormed()));
        if (tank.isEmpty()) return head.copy().append(Component.translatable("mi.port.empty"));
        return head.copy().append(": ").append(io.github.muxue1230.mi.logistics.fluid.FluidNames.name(tank.fluid()))
                .append(" " + tank.amount() + " / " + CAPACITY + " mB, " + Temperature.format(tank.temperature()));
    }

    @Override
    protected void pushToPort(PortBlockEntity target) {
        if (!(target instanceof FluidPortBlockEntity other) || tank.isEmpty()) return;
        long n = other.tank.fill(tank.content(), false);
        if (n > 0) {
            tank.drain(null, n, false);
            other.wake();
        }
    }

    @Override
    protected void pushToNeighbor(ServerLevel level, BlockPos target, Direction side) {
        if (tank.isEmpty()) return;
        if (level.getBlockState(target).getBlock() instanceof io.github.muxue1230.mi.logistics.pipe.PipeBlock) {
            io.github.muxue1230.mi.logistics.pipe.FluidNetworks.get(level).activate(target);
            return;
        }
        long n = platform().transfer().insertFluid(level, target, side, tank.fluid(), tank.amount(), tank.temperature(), false);
        if (n > 0) tank.drain(null, n, false);
    }

    @Override
    public void onBroken() {
        // 端口内的少量流体随端口一起损失（设施本体拆除时流体按 DropSink 规则留在世界里）
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.load(tag.getCompound("tank"));
    }
}
