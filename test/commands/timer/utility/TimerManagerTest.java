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

        // 2026-12-26 is a Saturday, 28 a Monday, 30 a Wednesday.
        checkText("There is `6:00` until the next ticket reset", TimerManager.checkTime(at(26, 6, 0)));
        checkText("There is `0:01` until the next ticket reset", TimerManager.checkTime(at(26, 23, 59)));
        checkText("There is `43:00` left until Peasuke arrives", TimerManager.checkCat2(at(27, 0, 0)));
        checkText("Now! There is `5:00` left until Peasuke leaves", TimerManager.checkCat2(at(28, 19, 0)));
        checkText("There is `43:00` left until Peasuke arrives", TimerManager.checkCat2(at(29, 0, 0)));
        checkText("Now! There is `0:01` left until Peasuke leaves", TimerManager.checkCat2(at(30, 23, 59)));
        System.out.println("OK");
    }

    private static void check(int hour, int minute, String expected) {
        checkText(expected, TimerManager.checkCat1(at(26, hour, minute)));
    }

    private static ZonedDateTime at(int day, int hour, int minute) {
        return ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, ZoneId.of("Asia/Tokyo"));
    }

    private static void checkText(String expected, String actual) {
        if (!actual.equals(expected)) throw new AssertionError("expected: " + expected + " but got: " + actual);
    }
}
