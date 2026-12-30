package pl.gentimer;

import java.util.regex.*;

/** Czyta czas z tekstu: "01:30", "1:02:03", "1m 30s", "90 sekund", "za 2 min". */
public final class TimeParser {
    private static final Pattern CLOCK = Pattern.compile("(?<!\\d)(?:(\\d{1,2}):)?(\\d{1,2}):([0-5]\\d)(?!\\d)");
    private static final Pattern UNIT = Pattern.compile(
        "(\\d{1,5})\\s*(godzin[ay]?|godz|h|minut[ay]?|min|m|sekund[ay]?|sek|s)(?!\\p{L})",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Zwraca milisekundy albo -1, gdy w tekście nie ma czasu. */
    public static long parse(String text) {
        String t = text.replaceAll("§.", "");
        Matcher c = CLOCK.matcher(t);
        if (c.find()) {
            long h = c.group(1) == null ? 0 : Long.parseLong(c.group(1));
            return (h * 3600 + Long.parseLong(c.group(2)) * 60 + Long.parseLong(c.group(3))) * 1000;
        }
        long sum = 0;
        boolean found = false;
        Matcher u = UNIT.matcher(t);
        while (u.find()) {
            char k = Character.toLowerCase(u.group(2).charAt(0));
            long mult = (k == 'g' || k == 'h') ? 3600 : k == 'm' ? 60 : 1;
            sum += Long.parseLong(u.group(1)) * mult;
            found = true;
        }
        return found ? sum * 1000 : -1;
    }
}
