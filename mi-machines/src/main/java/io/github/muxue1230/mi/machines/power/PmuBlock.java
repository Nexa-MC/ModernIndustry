package io.github.muxue1230.mi.machines.power;

import io.github.muxue1230.mi.api.control.ControlPoint;
import io.github.muxue1230.mi.core.gui.GuiDevice;
import io.github.muxue1230.mi.core.gui.GuiWriter;
import io.github.muxue1230.mi.machines.MiPower;
import io.github.muxue1230.mi.machines.control.DataNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * 同步相量测量装置 PMU（规格 4.4 末影珍珠 = 高稳频率基准）：贴在交流线路上，按全世界共用的时间基准
 * （额定频率、从第 0 刻起的参考相量）量出本电网的绝对相角。相距很远、没有连在一起的两张电网（或直流换流站两端），
 * 各装一台 PMU，PLC 把两台的 PHASE 相减就是两边的相角差，可以远程判断能否合闸、给构网型逆变站移相。
 * PLC 可读 PHASE（0.1°，−1800–1800，主读数）、FREQ（Hz）、VOLT（%）、MEASURING。
 */
public class PmuBlock extends Block implements EntityBlock {
    public PmuBlock(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PmuBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (l, pos, s, be) -> {
            if (l instanceof ServerLevel sl && be instanceof PmuBlockEntity p && sl.getGameTime() % 2 == 0) p.tick(sl);
        };
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(state.getBlock())) DataNetwork.changed();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!newState.is(state.getBlock())) DataNetwork.changed();
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.NAME_TAG) || !stack.has(DataComponents.CUSTOM_NAME)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PmuBlockEntity p) {
            p.setLabel(stack.getHoverName().getString());
            player.displayClientMessage(Component.translatable("mi.data.labeled", p.label()), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && io.github.muxue1230.mi.core.gui.GuiDevices.tryOpen(level, pos, player)) return InteractionResult.CONSUME;
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** 相量相对全世界参考相量（额定频率、第 0 刻相位 0）的相角，度，(−180, 180]。 */
    public static double absolutePhase(PhaseSource s, ServerLevel level, long now) {
        double ref = 360.0 * GridSync.ratedFrequency(level) * now / 20.0;
        double d = s.phase(now) - ref;
        d = ((d + 180) % 360 + 360) % 360 - 180;
        return d == -180 ? 180 : d;
    }

    /** 贴着的交流线路所在电网的相位参考；没有（未通电、直流、没贴线路）为 null。 */
    static @Nullable PhaseSource sourceAround(ServerLevel level, BlockPos pos) {
        LineNetworks nets = LineNetworks.get(level);
        for (Direction d : Direction.values()) {
            BlockPos p = pos.relative(d);
            if (!(level.getBlockState(p).getBlock() instanceof LineBlock line) || line.tier() == null) continue;
            LineNetworks.Net net = nets.cachedNetAt(p);
            if (net == null || net.reference() == null) continue;
            PhaseSource r = net.reference().root();
            if (r != null) return r;
        }
        return null;
    }

    public static class PmuBlockEntity extends BlockEntity implements ControlPoint, GuiDevice {
        private String label = "";
        private boolean measuring;
        private double phase, freq, volt;

        public PmuBlockEntity(BlockPos pos, BlockState state) {
            super(MiPower.PMU_BLOCK_ENTITY.get(), pos, state);
        }

        void tick(ServerLevel level) {
            PhaseSource s = sourceAround(level, worldPosition);
            measuring = s != null;
            if (s == null) {
                phase = freq = volt = 0;
                return;
            }
            long now = level.getGameTime();
            phase = absolutePhase(s, level, now);
            freq = s.frequency(now);
            volt = s.voltage(now);
        }

        public boolean measuring() {
            return measuring;
        }

        public double phase() {
            return phase;
        }

        @Override
        public String label() {
            return label.isEmpty() ? "pmu" : label;
        }

        @Override
        public void setLabel(String label) {
            this.label = label == null ? "" : label.trim();
            setChanged();
            DataNetwork.changed();
        }

        @Override
        public double readControl(String field) {
            return switch (field) {
                case "", "PHASE" -> measuring ? Math.round(phase * 10) : Double.NaN;
                case "FREQ" -> measuring ? Math.round(freq * 100) / 100.0 : Double.NaN;
                case "VOLT" -> measuring ? Math.round(volt * 1000) / 10.0 : Double.NaN;
                case "MEASURING" -> measuring ? 1 : 0;
                default -> Double.NaN;
            };
        }

        @Override
        public boolean writeControl(String field, double value) {
            return false;
        }

        @Override
        public void writeGui(GuiWriter out) {
            if (!measuring) {
                out.line(Component.translatable("mi.pmu.no_line"));
            } else {
                out.value(Component.translatable("mi.synchroscope.frequency"), String.format(Locale.ROOT, "%.2f Hz", freq));
                out.value(Component.translatable("mi.pmu.voltage"), String.format(Locale.ROOT, "%.1f%%", volt * 100));
                out.value(Component.translatable("mi.pmu.phase"), String.format(Locale.ROOT, "%+.1f°", phase));
                out.bar(Component.translatable("mi.synchroscope.needle"), (phase + 180) / 360.0, 0xFF5AA0E0,
                        Component.literal(String.format(Locale.ROOT, "%+.1f°", phase)));
            }
            out.editor(0, label, false, Component.translatable("mi.gui.label_hint"));
        }

        @Override
        public boolean guiText(ServerPlayer player, int id, String text) {
            if (id != 0) return false;
            setLabel(text);
            return true;
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            if (!label.isEmpty()) tag.putString("label", label);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            label = tag.getString("label");
        }
    }
}
