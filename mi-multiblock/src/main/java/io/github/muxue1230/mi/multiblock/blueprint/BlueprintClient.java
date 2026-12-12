package io.github.muxue1230.mi.multiblock.blueprint;

/** 客户端当前显示的建造投影（由平台层的渲染代码读取）。 */
public final class BlueprintClient {
    private static volatile BlueprintPayload current;

    private BlueprintClient() {}

    public static void accept(BlueprintPayload p) {
        current = p.total() < 0 ? null : p;
    }

    public static BlueprintPayload current() {
        return current;
    }
}
