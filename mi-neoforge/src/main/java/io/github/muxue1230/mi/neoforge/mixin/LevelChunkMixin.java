package io.github.muxue1230.mi.neoforge.mixin;

import io.github.muxue1230.mi.neoforge.MiBlockChangeHook;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 多方块变更捕获（多方块框架 4.2）：NeoForge 的方块事件覆盖不了爆炸、活塞、流体和其他模组直接 setBlock，
 * 而它们最终都经过 LevelChunk#setBlockState。这里只在新旧状态不同、且处于服务端时转发，O(1) 查找后入队，不做复验。
 * 世界生成阶段（ProtoChunk）不经过此处。
 */
@Mixin(LevelChunk.class)
public abstract class LevelChunkMixin {
    @Shadow
    @Final
    Level level;

    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void mi$onSetBlockState(BlockPos pos, BlockState state, boolean isMoving, CallbackInfoReturnable<BlockState> cir) {
        BlockState old = cir.getReturnValue();
        if (old != null && level instanceof ServerLevel serverLevel) {
            MiBlockChangeHook.onBlockChanged(serverLevel, pos, old, state);
        }
    }
}
