package commands.timer.utility;

import net.dv8tion.jda.api.utils.TimeFormat;

import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;

/**
 * JST-anchored timer math for {@code /Time} and {@code /TimeCat}.
 *
 * All output is computed in JST (Asia/Tokyo) because that's Another
 * Eden's server timezone; player-side wallclock doesn't matter, only the
 * game-server reset cadence does. The cadence is fixed:
 * <ul>
 *   <li>Ticket reset: 06:00, 12:00, 18:00, 24:00</li>
 *   <li>Langelo (cat 1): every day, 12:00 to 18:00</li>
 *   <li>Peasuke (cat 2): Monday, Wednesday and Friday, 19:00 to 24:00</li>
 * </ul>
 * Output uses Discord timestamps: each reader sees a countdown that keeps
 * itself current, and the moment in their own time zone.
 */
public class TimerManager {
    private static final ZoneId JST = ZoneId.of("Asia/Tokyo");
    private static final Set<DayOfWeek> EVERY_DAY = EnumSet.allOf(DayOfWeek.class);
    private static final Set<DayOfWeek> PEASUKE_DAYS =
            EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);

    public static String checkTime() { return checkTime(ZonedDateTime.now(JST)); }
    public static String checkCat1() { return checkCat1(ZonedDateTime.now(JST)); }
    public static String checkCat2() { return checkCat2(ZonedDateTime.now(JST)); }

    static String checkTime(ZonedDateTime now) {
        ZonedDateTime reset = now.truncatedTo(ChronoUnit.DAYS).plusHours((now.getHour() / 6 + 1) * 6);
        return "Next reset " + live(reset);
    }

    static String checkCat1(ZonedDateTime now) { return checkCat(now, "Langelo", EVERY_DAY, 12, 18); }
    static String checkCat2(ZonedDateTime now) { return checkCat(now, "Peasuke", PEASUKE_DAYS, 19, 24); }

    private static String checkCat(
            ZonedDateTime now, String cat, Set<DayOfWeek> days, int arriveHour, int leaveHour) {
        ZonedDateTime day = now.truncatedTo(ChronoUnit.DAYS);
        while (!days.contains(day.getDayOfWeek()) || !now.isBefore(day.plusHours(leaveHour))) {
            day = day.plusDays(1);
        }
        ZonedDateTime arrives = day.plusHours(arriveHour);
        if (now.isBefore(arrives)) {
            return "**" + cat + "** arrives " + live(arrives);
        }
        return "**" + cat + "** is here now and leaves " + live(day.plusHours(leaveHour));
    }

    private static String live(ZonedDateTime moment) {
        return TimeFormat.RELATIVE.format(moment) + "\n-# " + TimeFormat.DATE_TIME_SHORT.format(moment);
    }
}
