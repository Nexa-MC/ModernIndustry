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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * 同步表（主规格 4.6）：贴在断路器旁，显示两侧系统的频率差、电压差和相角差（转动的指针）；
 * 满足合闸条件时亮绿灯并输出红石信号。接数据线缆后 PLC 可读 FREQ_A、FREQ_B、DF、DV、PHASE（0.1°，−1800–1800）、
 * ALLOW、BREAKER，写 CLOSE / OPEN（脉冲）合闸、分闸。不内置自动准同期：怎么调转速和励磁由玩家或 PLC 决定。
 */
public class SynchroscopeBlock extends Block implements EntityBlock {
    public SynchroscopeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.LIT);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ScopeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return (l, pos, s, be) -> {
            if (l instanceof ServerLevel sl && be instanceof ScopeBlockEntity scope && sl.getGameTime() % 2 == 0) scope.tick(sl);
        };
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(BlockStateProperties.LIT) ? 15 : 0;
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
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ScopeBlockEntity s) {
            s.setLabel(stack.getHoverName().getString());
            player.displayClientMessage(Component.translatable("mi.data.labeled", s.label()), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && io.github.muxue1230.mi.core.gui.GuiDevices.tryOpen(level, pos, player)) return InteractionResult.CONSUME;
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static class ScopeBlockEntity extends BlockEntity implements ControlPoint, GuiDevice {
        private String label = "";
        private @Nullable BlockPos breaker;
        private boolean measuring;
        private double freqA, freqB, phase, dv;
        private boolean allow, closed;

        public ScopeBlockEntity(BlockPos pos, BlockState state) {
            super(MiPower.SYNCHROSCOPE_BLOCK_ENTITY.get(), pos, state);
        }

        void tick(ServerLevel level) {
            breaker = null;
            for (Direction d : Direction.values()) {
                BlockPos p = worldPosition.relative(d);
                if (level.getBlockState(p).getBlock() instanceof BreakerBlock) {
                    breaker = p;
                    break;
                }
            }
            measuring = false;
            allow = false;
            if (breaker != null) {
                closed = !level.getBlockState(breaker).getValue(BreakerBlock.OPEN);
                var sides = GridSync.sidesAround(level, breaker);
                long now = level.getGameTime();
                if (sides.size() >= 2) {
                    GridSync.Check c = GridSync.check(sides.get(0), sides.get(1), now);
                    measuring = true;
                    freqA = sides.get(0).frequency(now);
                    freqB = sides.get(1).frequency(now);
                    phase = c.phase();
                    dv = c.voltage();
                    allow = c.ok();
                } else if (sides.size() == 1) {
                    freqA = freqB = sides.get(0).frequency(now);
                    phase = dv = 0;
                }
            }
            BlockState s = getBlockState();
            if (s.getValue(BlockStateProperties.LIT) != allow) level.setBlock(worldPosition, s.setValue(BlockStateProperties.LIT, allow), 3);
        }

        public boolean allowClose() {
            return allow;
        }

        public double phaseDifference() {
            return phase;
        }

        @Override
        public String label() {
            return label.isEmpty() ? "synchroscope" : label;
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
                case "", "ALLOW" -> allow ? 1 : 0;
                case "FREQ_A" -> freqA;
                case "FREQ_B" -> freqB;
                case "DF" -> freqB - freqA;
                case "DV" -> Math.round(dv * 1000) / 10.0;
                case "PHASE" -> Math.round(phase * 10);
                case "BREAKER" -> closed ? 1 : 0;
                case "MEASURING" -> measuring ? 1 : 0;
                default -> Double.NaN;
            };
        }

        @Override
        public boolean writeControl(String field, double value) {
            if (breaker == null || !(level instanceof ServerLevel sl) || value <= 0) return false;
            return switch (field) {
                case "CLOSE" -> {
                    BreakerBlock.tryClose(sl, breaker, null);
                    yield true;
                }
                case "OPEN" -> {
                    if (sl.getBlockState(breaker).getBlock() instanceof BreakerBlock b) b.trip(sl, breaker);
                    yield true;
                }
                default -> false;
            };
        }

        @Override
        public void writeGui(GuiWriter out) {
            if (breaker == null) {
                out.line(Component.translatable("mi.synchroscope.no_breaker"));
            } else if (!measuring) {
                out.line(Component.translatable(closed ? "mi.synchroscope.closed" : "mi.synchroscope.one_side"));
                if (freqA > 0) out.value(Component.translatable("mi.synchroscope.frequency"), String.format(Locale.ROOT, "%.2f Hz", freqA));
            } else {
                out.value(Component.translatable("mi.synchroscope.frequency"), String.format(Locale.ROOT, "%.2f / %.2f Hz", freqA, freqB));
                out.value(Component.translatable("mi.synchroscope.df"), String.format(Locale.ROOT, "%+.2f Hz", freqB - freqA));
                out.value(Component.translatable("mi.synchroscope.dv"), String.format(Locale.ROOT, "%+.1f%%", dv * 100));
                out.value(Component.translatable("mi.synchroscope.phase"), String.format(Locale.ROOT, "%+.1f°", phase));
                // 「指针」：−180° 在左端，0° 在中间
                out.bar(Component.translatable("mi.synchroscope.needle"), (phase + 180) / 360.0, allow ? 0xFF4CC864 : 0xFFE05A3A,
                        Component.literal(String.format(Locale.ROOT, "%+.1f°", phase)));
                out.line(Component.translatable(allow ? "mi.synchroscope.allow" : "mi.synchroscope.wait")
                        .withStyle(allow ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED));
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
