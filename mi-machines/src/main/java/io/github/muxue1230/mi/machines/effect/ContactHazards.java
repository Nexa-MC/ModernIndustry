package io.github.muxue1230.mi.machines.effect;

import io.github.muxue1230.mi.api.energy.EnergyMedium;
import io.github.muxue1230.mi.api.energy.VoltageTier;
import io.github.muxue1230.mi.core.config.MiServerConfig;
import io.github.muxue1230.mi.machines.power.LineBlock;
import io.github.muxue1230.mi.machines.power.LineNetworks;
import io.github.muxue1230.mi.multiblock.world.StructureInstance;
import io.github.muxue1230.mi.multiblock.world.StructureWorld;
import io.github.muxue1230.mi.multiblock.world.StructureWorlds;
import io.github.muxue1230.mi.platform.MiPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;

/**
 * 玩家接触反应：贴着运行中的高温 / 带电 / 转动设施，碰到带电的裸导线或转动的传动轴，泡在化工流体和熔融金属里。
 * 每 10 tick 查一次每位玩家碰到的方块（创造、旁观模式不算），服务端配置 hazards 可整体关掉。
 */
public final class ContactHazards {
    public static final ResourceKey<DamageType> ELECTRIC_SHOCK = key("electric_shock");
    public static final ResourceKey<DamageType> MACHINERY = key("machinery");
    public static final ResourceKey<DamageType> CHEMICAL_BURN = key("chemical_burn");
    private static final int PERIOD = 10;

    private ContactHazards() {}

    private static ResourceKey<DamageType> key(String name) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, io.github.muxue1230.mi.api.MiConstants.id(name));
    }

    public static void init() {
        MiPlatform.get().events().onLevelTickEnd(level -> {
            if (level.getGameTime() % 20 == 0) LineNetworks.get(level).sweepSpinning();
            if (!MiServerConfig.hazards || level.getGameTime() % PERIOD != 0) return;
            for (ServerPlayer p : level.players()) {
                if (p.isCreative() || p.isSpectator() || !p.isAlive()) continue;
                check(level, p);
            }
        });
    }

    /** 查一位玩家：每类危害本轮最多触发一次。 */
    public static void check(ServerLevel level, net.minecraft.world.entity.LivingEntity p) {
        AABB box = p.getBoundingBox().inflate(0.06);
        StructureWorld sw = StructureWorlds.getIfPresent(level);
        boolean structureHit = false, lineHit = false;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = (int) Math.floor(box.minX); x <= (int) Math.floor(box.maxX); x++)
            for (int y = (int) Math.floor(box.minY); y <= (int) Math.floor(box.maxY); y++)
                for (int z = (int) Math.floor(box.minZ); z <= (int) Math.floor(box.maxZ); z++) {
                    m.set(x, y, z);
                    BlockState s = level.getBlockState(m);
                    if (s.isAir()) continue;
                    if (!structureHit && sw != null) {
                        StructureInstance inst = sw.structureAt(m);
                        if (inst != null && inst.active()
                                && inst.controller().getBlockState().getBlock() instanceof MachineControllerBlock mc
                                && structure(level, p, m.immutable(), mc.kind().hazard)) structureHit = true;
                    }
                    if (!lineHit && s.getBlock() instanceof LineBlock line && line(level, p, m.immutable(), line)) lineHit = true;
                }
        fluid(level, p);
    }

    private static boolean structure(ServerLevel level, net.minecraft.world.entity.LivingEntity p, BlockPos pos, MachineEffects.Hazard hazard) {
        switch (hazard) {
            case HOT -> {
                if (p.fireImmune() || p.hasEffect(MobEffects.FIRE_RESISTANCE)) return true;
                hurt(p, level.damageSources().hotFloor(), 2);
                p.igniteForSeconds(3);
                level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_BURN, SoundSource.PLAYERS, 0.6f, 1.2f);
            }
            case ELECTRIC -> shock(level, p, pos, 3, 0.6, 40);
            case MECHANICAL -> {
                hurt(p, source(level, MACHINERY), 2);
                push(p, pos, 0.5);
                level.playSound(null, p.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3f, 1.8f);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static boolean line(ServerLevel level, net.minecraft.world.entity.LivingEntity p, BlockPos pos, LineBlock line) {
        LineNetworks.Net net = LineNetworks.get(level).cachedNetAt(pos);
        if (net == null) return false;
        if (line.isShaft()) {
            if (net.lastRpm() <= 0) return false;
            hurt(p, source(level, MACHINERY), 1);
            push(p, pos, 0.3);
            return true;
        }
        if (!line.medium().equals(EnergyMedium.ELECTRIC) || net.currentType() == null) return false;
        VoltageTier tier = line.tier();
        if (line.ohmPerBlock() == 0) {
            // 超导电缆：液氮冷却，碰到冻伤
            p.setTicksFrozen(Math.min(p.getTicksRequiredToFreeze() + 60, p.getTicksFrozen() + 60));
            hurt(p, level.damageSources().freeze(), 1);
            return true;
        }
        // 低压、中压是绝缘电缆；高压、超高压是裸导线
        if (tier == null || tier.ordinal() < VoltageTier.HV.ordinal()) return false;
        shock(level, p, pos, tier == VoltageTier.HV ? 6 : 10, 1.0, 100);
        return true;
    }

    private static void shock(ServerLevel level, net.minecraft.world.entity.LivingEntity p, BlockPos pos, float damage, double knock, int slowTicks) {
        hurt(p, source(level, ELECTRIC_SHOCK), damage);
        push(p, pos, knock);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, damage >= 6 ? 1 : 0));
        if (damage >= 6) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 16, 0.3, 0.5, 0.3, 0.4);
        level.playSound(null, p.blockPosition(), SoundEvents.BEE_STING, SoundSource.PLAYERS, 0.8f, 0.6f);
    }

    private static void fluid(ServerLevel level, net.minecraft.world.entity.LivingEntity p) {
        Fluid f = fluidAt(level, BlockPos.containing(p.getX(), p.getY() + 0.1, p.getZ()));
        if (f == null) f = fluidAt(level, BlockPos.containing(p.getEyePosition()));
        if (f == null) return;
        var id = BuiltInRegistries.FLUID.getKey(f);
        if (!id.getNamespace().equals("mi")) return;
        String n = id.getPath();
        if (n.startsWith("molten_")) {
            if (p.fireImmune()) return;
            hurt(p, level.damageSources().lava(), 4);
            p.igniteForSeconds(8);
            return;
        }
        switch (n) {
            case "sulfuric_acid", "vanadium_electrolyte", "titanium_tetrachloride", "trichlorosilane" -> {
                hurt(p, source(level, CHEMICAL_BURN), 2);
                p.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0));
            }
            case "caustic_soda" -> {
                hurt(p, source(level, CHEMICAL_BURN), 1);
                p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
            }
            case "photoresist", "naphtha", "flotation_reagent", "light_oil_mix", "diesel" ->
                    p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0));
            case "crude_oil", "heavy_oil", "fuel_oil", "coal_tar" ->
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
            default -> {
            }
        }
    }

    private static Fluid fluidAt(ServerLevel level, BlockPos pos) {
        FluidState fs = level.getFluidState(pos);
        if (fs.isEmpty()) return null;
        Fluid f = fs.getType();
        return f instanceof FlowingFluid ff ? ff.getSource() : f;
    }

    private static DamageSource source(ServerLevel level, ResourceKey<DamageType> key) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key));
    }

    private static void hurt(net.minecraft.world.entity.LivingEntity p, DamageSource src, float amount) {
        p.hurt(src, (float) (amount * MiServerConfig.hazardDamageMultiplier));
    }

    private static void push(net.minecraft.world.entity.LivingEntity p, BlockPos from, double strength) {
        double dx = p.getX() - (from.getX() + 0.5), dz = p.getZ() - (from.getZ() + 0.5);
        if (dx * dx + dz * dz < 1e-4) dx = 1;
        p.knockback(strength, -dx, -dz);
        p.hurtMarked = true;
    }
}
