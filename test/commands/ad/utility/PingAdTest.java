package commands.ad.utility;

import java.util.Map;

/** Self-check without a test library: run its main method; it throws if a message is misread. */
public class PingAdTest {
    public static void main(String[] args) {
        check(" 5 5 1 g 2 r", "551g2r");
        check("551g2r", "551g2r");
        check("5 10 20 10", "5121");
        check("g r r", "grr");
        check("grrrr", "grrrr");
        check("1".repeat(5000), "1".repeat(5000));
        for (String chat : new String[]{"", "  ", "0", "50", "100", "5 0", "great", "5 ads"}) {
            check(chat, null);
        }
        if (!PingAd.amounts("551g2rr").equals(Map.of("CS5", 2, "CS10", 1, "CS20", 1, "Green", 1, "Red", 2))) {
            throw new AssertionError("ads are counted wrong");
        }
        System.out.println("OK");
    }

    private static void check(String message, String expected) {
        String actual = PingAd.parse(message);
        if (!java.util.Objects.equals(actual, expected)) {
            throw new AssertionError("\"" + message + "\" gave: " + actual);
        }
    }
}
