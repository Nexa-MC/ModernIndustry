package io.github.muxue1230.mi.multiblock.definition;

import io.github.muxue1230.mi.api.multiblock.PortRole;

import java.util.Map;

/**
 * 某类端口的数量上下限与默认角色。
 *
 * @param minByRole 按角色的最少数量（结构 JSON 的 {@code min_roles}），例如焦炉至少 2 个流体出料口才放得下焦油和煤气
 */
public record PortConstraint(int min, int max, PortRole defaultRole, Map<PortRole, Integer> minByRole) {
    public PortConstraint {
        minByRole = Map.copyOf(minByRole);
    }

    public PortConstraint(int min, int max, PortRole defaultRole) {
        this(min, max, defaultRole, Map.of());
    }
}
