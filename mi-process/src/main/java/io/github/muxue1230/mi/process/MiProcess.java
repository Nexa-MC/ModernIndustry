package io.github.muxue1230.mi.process;

import com.mojang.serialization.MapCodec;
import io.github.muxue1230.mi.api.MiConstants;
import io.github.muxue1230.mi.core.registry.MiRegistries;
import io.github.muxue1230.mi.platform.RegistryRef;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/** mi-process 的初始化：注册 mi:process 配方类型与序列化器。 */
public final class MiProcess {
    public static final RegistryRef<RecipeType<ProcessRecipe>> TYPE = MiRegistries.RECIPE_TYPES.register("process",
            () -> new RecipeType<>() {
                @Override
                public String toString() {
                    return MiConstants.id("process").toString();
                }
            });

    public static final RegistryRef<RecipeSerializer<ProcessRecipe>> SERIALIZER = MiRegistries.RECIPE_SERIALIZERS.register("process",
            () -> new RecipeSerializer<>() {
                private final StreamCodec<RegistryFriendlyByteBuf, ProcessRecipe> stream =
                        ByteBufCodecs.fromCodecWithRegistries(ProcessRecipe.CODEC.codec());

                @Override
                public MapCodec<ProcessRecipe> codec() {
                    return ProcessRecipe.CODEC;
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, ProcessRecipe> streamCodec() {
                    return stream;
                }
            });

    private MiProcess() {}

    public static void init() {
    }
}
