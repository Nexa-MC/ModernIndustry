package io.github.muxue1230.mi.machines.world;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * 带品位的矿石（主规格 8.8）：1 贫矿、2 中品位、3 富矿。品位由所在矿床决定（{@link OreDeposits}），
 * 掉落数量随品位增加，精准采集保留品位。
 */
public class GradedOreBlock extends Block {
    public static final IntegerProperty GRADE = IntegerProperty.create("grade", 1, 3);

    public GradedOreBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GRADE, 2));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, net.minecraft.world.level.block.state.BlockState> builder) {
        builder.add(GRADE);
    }
}
