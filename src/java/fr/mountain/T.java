package fr.mountain;

import net.minecraft.network.chat.*;

/**
 * Texts of the mod. The source is in English and the English text itself is the translation key, so that a
 * language file only has to list the other language. A compound text travels as one string, its arguments
 * separated by bars: "Back from %s|Emerald Gorge"; every part is translated on the player's side.
 */
public final class T {
    private static final java.util.regex.Pattern BULLET = java.util.regex.Pattern.compile("\\s*•\\s*");
    /** Marks what a player typed; the bars, holes and bullets inside it travel as other signs. */
    private static final char RAW = '\uE000';
    private static final String SIGNS = "|%•", STAND_INS = "\uE001\uE002\uE003";

    private T() {
    }

    /** A name chosen by a player: never translated, never cut, whatever signs it contains. */
    public static String raw(String s) {
        var b = new StringBuilder().append(RAW);
        for (char c : s.toCharArray()) {
            if (c < RAW || c > '\uE003') {
                b.append(SIGNS.indexOf(c) < 0 ? c : STAND_INS.charAt(SIGNS.indexOf(c)));
            }
        }
        return b.toString();
    }

    private static MutableComponent plain(String s) {
        var b = new StringBuilder();
        for (char c : s.substring(1).toCharArray()) {
            b.append(STAND_INS.indexOf(c) < 0 ? c : SIGNS.charAt(STAND_INS.indexOf(c)));
        }
        return Component.literal(b.toString());
    }

    /** Bullets separate independent pieces; signs ahead of a piece, bare figures and coloured gauges are left alone. */
    public static MutableComponent of(String s) {
        if (s == null || s.isEmpty()) {
            return Component.empty();
        }
        if (s.indexOf('•') < 0) {
            return piece(s);
        }
        MutableComponent all = Component.empty();
        int from = 0;
        for (var m = BULLET.matcher(s);;) {
            boolean more = m.find();
            if ((more ? m.start() : s.length()) > from) {
                all.append(piece(s.substring(from, more ? m.start() : s.length())));
            }
            if (!more) {
                return all;
            }
            all.append(m.group());
            from = m.end();
        }
    }

    private static MutableComponent piece(String s) {
        int k = 0;
        while (k < s.length() && !Character.isLetterOrDigit(s.charAt(k)) && s.charAt(k) != '%' && s.charAt(k) != RAW) {
            k++;
        }
        if (k == s.length() || Character.isDigit(s.charAt(k)) || s.indexOf('§') >= 0) {
            return Component.literal(s);
        }
        var words = read(new java.util.ArrayDeque<>(java.util.Arrays.asList(s.substring(k).split("\\|", -1))));
        return k == 0 ? words : Component.literal(s.substring(0, k)).append(words);
    }

    /** Prefix notation: a format is followed by as many arguments as it has holes, each of them possibly a format. */
    private static MutableComponent read(java.util.ArrayDeque<String> rest) {
        String s = rest.poll();
        if (s == null || s.isEmpty()) {
            return Component.empty();
        }
        if (s.charAt(0) == RAW) {
            return plain(s);
        }
        int holes = s.split("%s", -1).length - 1;
        if (holes == 0) {
            return Character.isLetter(s.charAt(0)) ? Component.translatable(s) : Component.literal(s);
        }
        Object[] a = new Object[holes];
        for (int k = 0; k < holes; k++) {
            a[k] = read(rest);
        }
        return Component.translatable(s, a);
    }

    /** Text with arguments that are numbers, encoded texts or components. */
    public static MutableComponent of(String s, Object... args) {
        Object[] a = new Object[args.length];
        for (int k = 0; k < a.length; k++) {
            a[k] = args[k] instanceof String t ? of(t) : args[k];
        }
        return Component.translatable(s, a);
    }

    /** Compound text to be stored or handed on as a string; it can be the argument of another one. */
    public static String pack(String s, Object... args) {
        StringBuilder b = new StringBuilder(s);
        for (Object o : args) {
            b.append('|').append(o);
        }
        return b.toString();
    }
}
