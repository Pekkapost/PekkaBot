package commands.timer.utility;

import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Self-check without a test library: run its main method; it throws if a countdown is wrong. */
public class TimerManagerTest {
    public static void main(String[] args) {
        check(0, 0, "arrives", 26, 12);
        check(11, 59, "arrives", 26, 12);
        check(12, 0, "is here now and leaves", 26, 18);
        check(17, 59, "is here now and leaves", 26, 18);
        check(18, 0, "arrives", 27, 12);
        check(23, 59, "arrives", 27, 12);

        // 2026-12-26 is a Saturday, 28 a Monday, 30 a Wednesday.
        checkText("Next reset " + live(26, 12), TimerManager.checkTime(at(26, 6, 0)));
        checkText("Next reset " + live(27, 0), TimerManager.checkTime(at(26, 23, 59)));
        checkText("**Peasuke** arrives " + live(28, 19), TimerManager.checkCat2(at(27, 0, 0)));
        checkText("**Peasuke** is here now and leaves " + live(29, 0), TimerManager.checkCat2(at(28, 19, 0)));
        checkText("**Peasuke** arrives " + live(30, 19), TimerManager.checkCat2(at(29, 0, 0)));
        checkText("**Peasuke** is here now and leaves " + live(31, 0), TimerManager.checkCat2(at(30, 23, 59)));
        System.out.println("OK");
    }

    private static void check(int hour, int minute, String expected, int day, int nextHour) {
        checkText("**Langelo** " + expected + " " + live(day, nextHour), TimerManager.checkCat1(at(26, hour, minute)));
    }

    private static String live(int day, int hour) {
        long moment = at(day, hour, 0).toEpochSecond();
        return "<t:" + moment + ":R>\n-# <t:" + moment + ":f>";
    }

    private static ZonedDateTime at(int day, int hour, int minute) {
        return ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, ZoneId.of("Asia/Tokyo"));
    }

    private static void checkText(String expected, String actual) {
        if (!actual.equals(expected)) throw new AssertionError("expected: " + expected + " but got: " + actual);
    }
}
