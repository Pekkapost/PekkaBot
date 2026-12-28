package manager.utility;

import java.sql.*;
import java.util.Map;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Raw SQLite access layer — the only class that touches JDBC.
 *
 * Schema lives in this file. The DB file and any missing table are created
 * on connect; changing an existing table is a one-time {@code sqlite3} step
 * at deploy time (no migrations).
 *
 * Tables:
 * <pre>
 *   Chronos   — Id, Points
 *   WhiteGate — Id, Drawer, Window, Bed, Lake, Plant, Left, Middle, Right,
 *               Boat, Door, Element, Balloon, Well, Varuo (+ *F failure columns)
 *   Ad        — Id, CS5, CS10, CS20, Green, Red
 *   Shion     — count
 *   Undone    — MessageId of each receipt whose Undo was pressed
 * </pre>
 *
 * Higher-level callers go through {@link manager.SQLManager}, which holds
 * the singleton {@link SQL} instance. Every public method here is
 * {@code synchronized} so JDA listener threads can't collide — SQLite is
 * single-writer, so the monitor is the cheapest correct lock.
 *
 * Crash-safety is provided by SQLite's WAL; this layer deliberately does
 * not apply the tmp+rename pattern from {@link DESIGN.md} §15, which
 * would corrupt the WAL.
 */
public class SQL {
    private static final Logger logger = LoggerFactory.getLogger(SQL.class);
    private final Connection c;

    private static final String[] SCHEMA = {
            "Chronos (Id int primary key, Points int default 0)",
            "WhiteGate (Id int primary key, "
                    + "Drawer int default 0, Window int default 0, Bed int default 0, Lake int default 0, "
                    + "Plant int default 0, Left int default 0, Middle int default 0, Right int default 0, "
                    + "Boat int default 0, Door int default 0, Element int default 0, Balloon int default 0, "
                    + "Well int default 0, Varuo int default 0, DrawerF int default 0, WindowF int default 0, "
                    + "BedF int default 0, LakeF int default 0, PlantF int default 0, LeftF int default 0, "
                    + "MiddleF int default 0, RightF int default 0, BoatF int default 0, DoorF int default 0, "
                    + "ElementF int default 0, BalloonF int default 0, WellF int default 0)",
            "Ad (Id int primary key, CS5 int default 0, CS10 int default 0, CS20 int default 0, "
                    + "Green int default 0, Red int default 0)",
            "Shion (count int default 0)",
            "Undone (MessageId int primary key)"
    };

    /** Opens the database, creating missing tables. Throws if it can't be used. */
    public SQL(String path) {
        try {
            // Explicit, because a merged jar can lose the driver's service entry.
            Class.forName("org.sqlite.JDBC");
            c = DriverManager.getConnection("jdbc:sqlite:" + path);
            try (Statement s = c.createStatement()) {
                for (String table : SCHEMA) s.execute("CREATE TABLE IF NOT EXISTS " + table);
                s.execute("INSERT INTO Shion (count) SELECT 0 WHERE NOT EXISTS (SELECT 1 FROM Shion)");
            }
            logger.info("SQLite connected");
        } catch (ClassNotFoundException | SQLException e) {
            throw new IllegalStateException("Can't open the database at " + path, e);
        }
    }

    // -----------------------------------------------------------------------
    // Saving a member's counters
    // -----------------------------------------------------------------------

    /**
     * Adds {@code amounts} (column → how many) to a member's row, creating it
     * if needed. All of it is saved or none; returns whether it was saved.
     *
     * Table and column names go into the SQL as they are, so they must come
     * from code and never from a message.
     */
    public synchronized boolean add(String table, String id, Map<String, Integer> amounts) {
        String columns = String.join(", ", amounts.keySet());
        String updates = amounts.keySet().stream()
                .map(column -> column + " = " + column + " + excluded." + column)
                .collect(Collectors.joining(", "));
        String query = "INSERT INTO " + table + " (Id, " + columns + ") VALUES (?" + ", ?".repeat(amounts.size())
                + ") ON CONFLICT(Id) DO UPDATE SET " + updates;
        try (PreparedStatement ps = c.prepareStatement(query)) {
            ps.setString(1, id);
            int index = 2;
            for (int amount : amounts.values()) ps.setInt(index++, amount);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            logger.error("SQLite could not save to {}", table, e);
            return false;
        }
    }

    /**
     * Takes back what {@link #add} saved for the receipt {@code messageId}.
     *
     * A receipt counts once however often this runs, also after a restart, so
     * a double tap can't subtract twice. Returns false if it couldn't be saved.
     */
    public synchronized boolean undo(String messageId, String table, String id, Map<String, Integer> amounts) {
        String updates = amounts.keySet().stream()
                .map(column -> column + " = MAX(0, " + column + " - ?)")
                .collect(Collectors.joining(", "));
        try {
            c.setAutoCommit(false);
            try (PreparedStatement claim = c.prepareStatement("INSERT OR IGNORE INTO Undone (MessageId) VALUES (?)");
                 PreparedStatement subtract = c.prepareStatement("UPDATE " + table + " SET " + updates + " WHERE Id = ?")) {
                claim.setString(1, messageId);
                if (claim.executeUpdate() == 1) {
                    int index = 1;
                    for (int amount : amounts.values()) subtract.setInt(index++, amount);
                    subtract.setString(index, id);
                    subtract.executeUpdate();
                }
                c.commit();
                return true;
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            logger.error("SQLite could not undo a save to {}", table, e);
            return false;
        }
    }

    // -----------------------------------------------------------------------
    // Points (Chronos table)
    // -----------------------------------------------------------------------

    public synchronized int getPoints(String id) {
        try {
            try (PreparedStatement ps = c.prepareStatement("SELECT * FROM Chronos WHERE Id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) return rs.getInt("Points");
                }
            }
        } catch (SQLException e) {
            logger.error("SQLite getPoints error", e);
        }
        return 0;
    }

    // -----------------------------------------------------------------------
    // WhiteGate (per-user + totals)
    // -----------------------------------------------------------------------

    public synchronized int[] getWhiteGate(String id) {
        try {
            try (PreparedStatement ps = c.prepareStatement("SELECT * FROM WhiteGate WHERE Id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new int[]{
                            rs.getInt("Drawer"),   rs.getInt("Window"),   rs.getInt("Bed"),
                            rs.getInt("Lake"),     rs.getInt("Plant"),
                            rs.getInt("Left"),     rs.getInt("Middle"),   rs.getInt("Right"),
                            rs.getInt("Boat"),     rs.getInt("Door"),
                            rs.getInt("Element"),  rs.getInt("Balloon"),  rs.getInt("Well"),  rs.getInt("Varuo"),
                            rs.getInt("DrawerF"),  rs.getInt("WindowF"),  rs.getInt("BedF"),
                            rs.getInt("LakeF"),    rs.getInt("PlantF"),
                            rs.getInt("LeftF"),    rs.getInt("MiddleF"),  rs.getInt("RightF"),
                            rs.getInt("BoatF"),    rs.getInt("DoorF"),
                            rs.getInt("ElementF"), rs.getInt("BalloonF"), rs.getInt("WellF")
                        };
                    } else {
                        logger.warn("SQLite getWhiteGate: user not found");
                    }
                }
            }
        } catch (SQLException e) {
            logger.error("SQLite getWhiteGate error", e);
        }
        return new int[]{0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0};
    }

    public synchronized int[] getTotalWhiteGate() {
        try {
            final String query =
                "SELECT SUM(Drawer) as 'Drawer', SUM(Window) as 'Window', SUM(Bed) as 'Bed'," +
                "SUM(Lake) as 'Lake', SUM(Plant) as 'Plant', SUM(Left) as 'Left', SUM(Middle) as 'Middle', SUM(Right) as 'Right'," +
                "SUM(Boat) as 'Boat', SUM(Door) as 'Door', SUM(Element) as 'Element', SUM(Balloon) as 'Balloon'," +
                "SUM(Well) as 'Well', SUM(Varuo) as 'Varuo', SUM(DrawerF) as 'DrawerF', SUM(WindowF) as 'WindowF'," +
                "SUM(BedF) as 'BedF', SUM(LakeF) as 'LakeF', SUM(PlantF) as 'PlantF', SUM(LeftF) as 'LeftF'," +
                "SUM(MiddleF) as 'MiddleF', SUM(RightF) as 'RightF', SUM(BoatF) as 'BoatF', SUM(DoorF) as 'DoorF'," +
                "SUM(ElementF) as 'ElementF', SUM(BalloonF) as 'BalloonF', SUM(WellF) as 'WellF' FROM WhiteGate";
            try (PreparedStatement ps = c.prepareStatement(query);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new int[]{
                        rs.getInt("Drawer"),   rs.getInt("Window"),   rs.getInt("Bed"),
                        rs.getInt("Lake"),     rs.getInt("Plant"),
                        rs.getInt("Left"),     rs.getInt("Middle"),   rs.getInt("Right"),
                        rs.getInt("Boat"),     rs.getInt("Door"),
                        rs.getInt("Element"),  rs.getInt("Balloon"),  rs.getInt("Well"),  rs.getInt("Varuo"),
                        rs.getInt("DrawerF"),  rs.getInt("WindowF"),  rs.getInt("BedF"),
                        rs.getInt("LakeF"),    rs.getInt("PlantF"),
                        rs.getInt("LeftF"),    rs.getInt("MiddleF"),  rs.getInt("RightF"),
                        rs.getInt("BoatF"),    rs.getInt("DoorF"),
                        rs.getInt("ElementF"), rs.getInt("BalloonF"), rs.getInt("WellF")
                    };
                }
            }
        } catch (SQLException e) {
            logger.error("SQLite getTotalWhiteGate error", e);
        }
        return new int[]{0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0,0};
    }

    // -----------------------------------------------------------------------
    // Ads (per-user + totals)
    // -----------------------------------------------------------------------

    public synchronized int[] getAd(String id) {
        try {
            try (PreparedStatement ps = c.prepareStatement("SELECT * FROM Ad WHERE Id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new int[]{
                            rs.getInt("CS5"), rs.getInt("CS10"), rs.getInt("CS20"),
                            rs.getInt("Green"), rs.getInt("Red")
                        };
                    } else {
                        logger.warn("SQLite getAd: user not found");
                    }
                }
            }
        } catch (SQLException e) {
            logger.error("SQLite getAd error", e);
        }
        return new int[]{0,0,0,0,0};
    }

    public synchronized int[] getAdTotal() {
        try {
            final String query =
                "SELECT SUM(CS5) as 'CS5', SUM(CS10) as 'CS10', SUM(CS20) as 'CS20'," +
                "SUM(Red) as 'Red', SUM(Green) as 'Green' FROM Ad";
            try (PreparedStatement ps = c.prepareStatement(query);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new int[]{
                        rs.getInt("CS5"), rs.getInt("CS10"), rs.getInt("CS20"),
                        rs.getInt("Green"), rs.getInt("Red")
                    };
                }
            }
        } catch (SQLException e) {
            logger.error("SQLite getAdTotal error", e);
        }
        return new int[]{0,0,0,0,0};
    }

    // -----------------------------------------------------------------------
    // Shion (single-row counter)
    // -----------------------------------------------------------------------

    /** Adds one to the Shion counter and returns the new value, or 0 if it couldn't be saved. */
    public synchronized int updateShion() {
        try (PreparedStatement ps = c.prepareStatement("UPDATE Shion SET count = count + 1 RETURNING count");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt("count") : 0;
        } catch (SQLException e) {
            logger.error("SQLite updateShion error", e);
            return 0;
        }
    }

    // -----------------------------------------------------------------------
    // Lifecycle
    // -----------------------------------------------------------------------

    public synchronized void close() {
        try {
            c.close();
        } catch (SQLException e) {
            logger.error("SQLite close error", e);
        }
    }
}
