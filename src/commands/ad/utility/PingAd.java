package commands.ad.utility;

import manager.SQLManager;

import java.util.HashMap;
import java.util.Map;

/**
 * Parses an ad-result shorthand string and persists it to the Ad table.
 *
 * The body is a stream of shorthand, with or without spaces between:
 * <ul>
 *   <li>{@code 5} → CS5 (5-Chronos-Stone ad)</li>
 *   <li>{@code 1} or {@code 10} → CS10</li>
 *   <li>{@code 2} or {@code 20} → CS20</li>
 *   <li>{@code g} → Green key</li>
 *   <li>{@code r} → Red key</li>
 * </ul>
 */
public class PingAd {
    /** Most ads one message may report, so a typo or a prank can't flood the totals. */
    public static final int MAX_ADS = 20;

    /**
     * The message as one character per ad (5, 1, 2, g or r), or null if it
     * isn't an ad report.
     */
    public static String parse(String message) {
        if (message.isBlank() || !message.matches("(?:10?|20?|[5gr\\s])*+")) return null;
        return message.replaceAll("[0\\s]", "");
    }

    /** Records the ads from {@link #parse} and returns them as text; null if they couldn't be saved. */
    public static String check(String id, String ads) {
        Map<String, Integer> amounts = new HashMap<>();
        StringBuilder output = new StringBuilder();
        for (char c : ads.toCharArray()) {
            String column = switch (c) {
                case '5' -> "CS5";
                case '1' -> "CS10";
                case '2' -> "CS20";
                case 'g' -> "Green";
                default -> "Red";
            };
            amounts.merge(column, 1, Integer::sum);
            output.append(switch (c) {
                case '1' -> "10";
                case '2' -> "20";
                default -> String.valueOf(c).toUpperCase();
            }).append(" ");
        }
        return SQLManager.updateAd(id, amounts) ? output.toString() : null;
    }
}
