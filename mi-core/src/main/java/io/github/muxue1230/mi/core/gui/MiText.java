package io.github.muxue1230.mi.core.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * 可翻译的提示文字，以字符串形式在服务端传来传去（异常消息、程序错误、存档字段），显示时才变成按玩家语言翻译的文字。
 * 编码：{@code \u0001键\u0002参数\u0002参数}；不带标记的字符串原样显示。
 */
public final class MiText {
    private static final char MARK = '\u0001';
    private static final char SEP = '\u0002';

    private MiText() {}

    public static String key(String key, Object... args) {
        StringBuilder b = new StringBuilder().append(MARK).append(key);
        for (Object a : args) b.append(SEP).append(a);
        return b.toString();
    }

    public static MutableComponent of(String s) {
        if (s == null || s.isEmpty() || s.charAt(0) != MARK) return Component.literal(s == null ? "" : s);
        String[] parts = s.substring(1).split(String.valueOf(SEP), -1);
        Object[] args = new Object[parts.length - 1];
        System.arraycopy(parts, 1, args, 0, args.length);
        return Component.translatable(parts[0], args);
    }
}
