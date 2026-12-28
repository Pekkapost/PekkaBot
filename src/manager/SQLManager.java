package manager;

import manager.utility.SQL;
import util.Paths;

import java.util.Map;

/**
 * Static facade in front of the singleton {@link SQL} instance.
 *
 * Holds the lone SQL connection for the bot's lifetime and re-exposes
 * each operation as a static method so callers (commands, the message
 * listener) don't have to thread a SQL reference around. Renaming or
 * adding queries means touching both this class and {@link SQL}; the
 * one-liner per method keeps the indirection cheap.
 */
public class SQLManager {
    static SQL sql;

    /** Call once at startup, before anything else here. Throws if the database can't be used. */
    public static void open() { sql = new SQL(Paths.dataPath("PekkaBot.db")); }

    public static int getPoints(String id)      { return sql.getPoints(id); }
    // 5 points per qualifying message — the Chronos economy is balanced
    // around this rate. Changing it would inflate every historical row.
    public static boolean updatePoints(String id) { return sql.add("Chronos", id, Map.of("Points", 5)); }

    // --- WhiteGate ---
    public static int[] getWhiteGate(String id)                                    { return sql.getWhiteGate(id); }
    public static int[] getTotalWhiteGate()                                        { return sql.getTotalWhiteGate(); }
    public static boolean updateWhiteGate(String id, Map<String, Integer> amounts) { return sql.add("WhiteGate", id, amounts); }

    // --- Ad ---
    public static int[] getAd(String id)                 { return sql.getAd(id); }
    public static int[] getTotalAd()                     { return sql.getAdTotal(); }
    public static boolean updateAd(String id, Map<String, Integer> amounts) { return sql.add("Ad", id, amounts); }

    /** Takes back one receipt from the WhiteGate or Ad table, at most once. */
    public static boolean undo(String messageId, String table, String id, Map<String, Integer> amounts) {
        return sql.undo(messageId, table, id, amounts);
    }

    // --- Shion ---
    public static int updateShion() { return sql.updateShion(); }

    public static void close() { sql.close(); }
}
