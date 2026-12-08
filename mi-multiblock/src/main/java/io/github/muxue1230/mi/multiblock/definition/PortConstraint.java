package io.github.muxue1230.mi.multiblock.definition;

import io.github.muxue1230.mi.api.multiblock.PortRole;

/** 某类端口的数量上下限与默认角色。 */
public record PortConstraint(int min, int max, PortRole defaultRole) {
}
