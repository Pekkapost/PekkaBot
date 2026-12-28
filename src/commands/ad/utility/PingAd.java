package commands.ad.utility;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Parses an ad-result shorthand string into columns of the Ad table.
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

    /** The columns of the ads from {@link #parse}, each with how many to add to it. */
    public static Map<String, Integer> amounts(String ads) {
        Map<String, Integer> amounts = new LinkedHashMap<>();
        for (char c : ads.toCharArray()) {
            String column = switch (c) {
                case '5' -> "CS5";
                case '1' -> "CS10";
                case '2' -> "CS20";
                case 'g' -> "Green";
                default -> "Red";
            };
            amounts.merge(column, 1, Integer::sum);
        }
        return amounts;
    }
}
