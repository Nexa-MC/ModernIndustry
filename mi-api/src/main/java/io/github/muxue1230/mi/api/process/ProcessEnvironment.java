package io.github.muxue1230.mi.api.process;

import io.github.muxue1230.mi.api.capability.CapabilitySet;
import io.github.muxue1230.mi.api.material.PurityGrade;

/**
 * 工艺执行时可查询的环境（主规格 7.2 ProcessContext）：温度、压力、可用能力（含催化剂）、洁净度。
 */
public interface ProcessEnvironment {
    /** 当前工作温度，0.1 K。 */
    int temperature();

    /** 当前压力，Pa。 */
    long pressure();

    /** 结构能力集：加热、搅拌、催化床、机床工序…… */
    CapabilitySet capabilities();

    /** 洁净度等级，0 = 普通环境（T4 洁净室才 > 0）。 */
    default int cleanliness() {
        return 0;
    }

    /** 本次可提供的功率 W；供能不足时工艺按比例减速（欠压）。 */
    long availablePower();

    /** 某种能源介质可提供的功率 W。默认不区分介质。 */
    default long availablePower(io.github.muxue1230.mi.api.energy.EnergyMedium medium) {
        return availablePower();
    }

    /** 输入物料的最低纯度（由工艺引擎按实际投料算出）。 */
    default PurityGrade inputPurity() {
        return PurityGrade.CRUDE;
    }
}
