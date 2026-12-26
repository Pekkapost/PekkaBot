package commands.ad.utility;

import manager.SQLManager;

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
     * isn't an ad report. "grr" is a noise, not three keys, so three or more
     * key letters in a row need spaces between them.
     */
    public static String parse(String message) {
        if (message.isBlank() || !message.matches("(?:10?|20?|[5gr\\s])*+")) return null;
        if (message.matches("(?s).*[gr]{3}.*")) return null;
        return message.replaceAll("[0\\s]", "");
    }

    /** Records each ad in {@code ads}, as returned by {@link #parse}. */
    public static String check(String id, String ads) {
        String output = "";
        for (char c : ads.toCharArray()) {
            if (c == '5') { SQLManager.updateAd(id, "CS5");    output += "5 ";  }
            if (c == '1') { SQLManager.updateAd(id, "CS10");   output += "10 "; }
            if (c == '2') { SQLManager.updateAd(id, "CS20");   output += "20 "; }
            if (c == 'g') { SQLManager.updateAd(id, "Green");  output += "G ";  }
            if (c == 'r') { SQLManager.updateAd(id, "Red");    output += "R ";  }
        }
        return output;
    }
}
