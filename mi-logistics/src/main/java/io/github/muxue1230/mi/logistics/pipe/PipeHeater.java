package io.github.muxue1230.mi.logistics.pipe;

/** 电伴热管道的方块实体：管网求解时向它要这段时间里补给流体的热功率。 */
public interface PipeHeater {
    /**
     * 消耗自己储存的电能给管道加热。
     *
     * @param ticks 距上次求解的 tick 数
     * @return 这段时间的平均加热功率 W
     */
    double drawHeat(int ticks);
}
