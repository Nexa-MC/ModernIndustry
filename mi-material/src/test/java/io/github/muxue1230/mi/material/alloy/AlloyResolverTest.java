package io.github.muxue1230.mi.material.alloy;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** 主规格 2.5：按实际投料比例判定合金，偏离区间产出不合格合金。 */
class AlloyResolverTest {
    static final ResourceLocation CU = ResourceLocation.parse("mi:copper");
    static final ResourceLocation ZN = ResourceLocation.parse("mi:zinc");
    static final ResourceLocation SN = ResourceLocation.parse("mi:tin");
    static final AlloyDefinition BRASS = new AlloyDefinition(ResourceLocation.parse("mi:brass"),
            List.of(new AlloyDefinition.Component(CU, 0.60, 0.70), new AlloyDefinition.Component(ZN, 0.30, 0.40)));
    static final AlloyDefinition BRONZE = new AlloyDefinition(ResourceLocation.parse("mi:bronze"),
            List.of(new AlloyDefinition.Component(CU, 0.85, 0.92), new AlloyDefinition.Component(SN, 0.08, 0.15)));
    static final List<AlloyDefinition> ALLOYS = List.of(BRASS, BRONZE);

    @Test
    void sixCopperThreeZincIsBrass() {
        var r = AlloyResolver.resolve(Map.of(CU, 6 * 144L, ZN, 3 * 144L), ALLOYS);
        assertEquals(BRASS, AlloyResolver.asAlloy(r).orElseThrow());
    }

    @Test
    void eightCopperOneTinIsBronze() {
        var r = AlloyResolver.resolve(Map.of(CU, 8 * 144L, SN, 144L), ALLOYS);
        assertEquals(BRONZE, AlloyResolver.asAlloy(r).orElseThrow());
    }

    @Test
    void wrongRatioIsOffSpec() {
        assertInstanceOf(AlloyResolver.Result.OffSpec.class, AlloyResolver.resolve(Map.of(CU, 5L, ZN, 5L), ALLOYS));
    }

    @Test
    void extraComponentIsOffSpec() {
        assertInstanceOf(AlloyResolver.Result.OffSpec.class,
                AlloyResolver.resolve(Map.of(CU, 640L, ZN, 340L, SN, 20L), ALLOYS));
    }

    @Test
    void singleMetalIsPureAndNothingIsEmpty() {
        assertInstanceOf(AlloyResolver.Result.Pure.class, AlloyResolver.resolve(Map.of(CU, 144L), ALLOYS));
        assertInstanceOf(AlloyResolver.Result.Empty.class, AlloyResolver.resolve(Map.of(), ALLOYS));
    }
}
