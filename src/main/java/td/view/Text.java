package td.view;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/** Короткие помощники для надписей. */
public final class Text {
    private Text() {}

    public static final TextColor GOLD = TextColor.color(0xFFC83D), EXP = TextColor.color(0x7FE85A), GRAY = TextColor.color(0xA8B0B8), DIM = TextColor.color(0x6B737C), WHITE = TextColor.color(0xF4F6F8), BAD = TextColor.color(0xFF6B5E), GOOD = TextColor.color(0x6BE07A), SKY = TextColor.color(0x7CC8FF);
    public static final TextColor[] TEAM = {TextColor.color(0x5B8CFF), TextColor.color(0xFF5B5B)};
    public static final NamedTextColor[] TEAM_NAMED = {NamedTextColor.BLUE, NamedTextColor.RED};
    public static final String[] TEAM_NAME = {"Синие", "Красные"};
    private static final String[] ROMAN = {"0", "I", "II", "III", "IV", "V", "VI"};
    private static final DecimalFormat WHOLE, TENTH;

    static {
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.ROOT);
        s.setGroupingSeparator(' ');
        s.setDecimalSeparator(',');
        WHOLE = new DecimalFormat("#,##0", s);
        TENTH = new DecimalFormat("#,##0.#", s);
    }

    /** Надпись без курсива: в названиях предметов Minecraft по умолчанию наклоняет текст. */
    public static Component of(String t, TextColor c) {
        return Component.text(t, c).decoration(TextDecoration.ITALIC, false);
    }

    public static Component bold(String t, TextColor c) {
        return of(t, c).decorate(TextDecoration.BOLD);
    }

    /** Части надписи подряд: цвет, текст, цвет, текст. */
    public static Component line(Object... parts) {
        Component r = Component.empty().decoration(TextDecoration.ITALIC, false);
        for (int i = 0; i < parts.length; i += 2) r = r.append(Component.text(String.valueOf(parts[i + 1]), (TextColor) parts[i]));
        return r;
    }

    public static String num(double v) {
        return WHOLE.format(Math.floor(v + 1e-9));
    }

    /** 43 монеты, 1 200 монет. */
    public static String coins(double v) {
        return num(v) + " " + form((long) Math.floor(v + 1e-9), "монета", "монеты", "монет");
    }

    public static String dec(double v) {
        return TENTH.format(v);
    }

    public static String roman(int n) {
        return ROMAN[Math.max(0, Math.min(6, n))];
    }

    public static String time(double seconds) {
        int s = (int) Math.max(0, Math.ceil(seconds));
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    /** 1 моб, 2 моба, 5 мобов. */
    public static String plural(long n, String one, String few, String many) {
        return n + " " + form(n, one, few, many);
    }

    private static String form(long n, String one, String few, String many) {
        long a = Math.abs(n) % 100, b = a % 10;
        return a > 10 && a < 20 ? many : b == 1 ? one : b >= 2 && b <= 4 ? few : many;
    }

    /** Полоска из n делений, заполненная на долю k. */
    public static Component bar(double k, int n, TextColor on, TextColor off) {
        int f = (int) Math.ceil(Math.max(0, Math.min(1, k)) * n - 1e-9);
        return Component.text("▌".repeat(f), on).append(Component.text("▌".repeat(n - f), off));
    }
}
