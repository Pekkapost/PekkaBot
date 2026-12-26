package commands.timer.utility;

import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Self-check without a test library: run its main method; it throws if a countdown is wrong. */
public class TimerManagerTest {
    public static void main(String[] args) {
        check(0, 0, "There is `12:00` left until Langelo arrives");
        check(11, 59, "There is `0:01` left until Langelo arrives");
        check(12, 0, "Now! There is `6:00` left until Langelo leaves");
        check(17, 59, "Now! There is `0:01` left until Langelo leaves");
        check(18, 0, "There is `18:00` left until Langelo arrives");
        check(20, 0, "There is `16:00` left until Langelo arrives");
        check(23, 59, "There is `12:01` left until Langelo arrives");
        System.out.println("OK");
    }

    private static void check(int hour, int minute, String expected) {
        String actual = TimerManager.checkCat1(
                ZonedDateTime.of(2026, 12, 26, hour, minute, 0, 0, ZoneId.of("Asia/Tokyo")));
        if (!actual.equals(expected)) {
            throw new AssertionError(hour + ":" + minute + " gave: " + actual);
        }
    }
}
