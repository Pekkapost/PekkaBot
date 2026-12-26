package manager.utility;

import java.io.File;
import java.util.Arrays;
import java.util.Map;

/** Self-check on a temporary database: run its main method; it throws if saving goes wrong. */
public class SQLTest {
    public static void main(String[] args) throws Exception {
        File file = File.createTempFile("PekkaBotTest", ".db");
        file.deleteOnExit();
        SQL sql = new SQL(file.getPath());
        String member = "218781547854168064";

        check(sql.add("Chronos", member, Map.of("Points", 5)) && sql.add("Chronos", member, Map.of("Points", 5)));
        check(sql.getPoints(member) == 10);

        check(sql.add("Ad", member, Map.of("CS5", 2, "Green", 1)) && sql.add("Ad", member, Map.of("CS5", 1, "Red", 4)));
        check(Arrays.equals(sql.getAd(member), new int[]{3, 0, 0, 1, 4}));

        check(sql.add("WhiteGate", member, Map.of("drawer", 1, "lake", 1, "leftF", 1)));
        int[] gates = sql.getWhiteGate(member);
        check(gates[0] == 1 && gates[3] == 1 && gates[19] == 1 && Arrays.stream(gates).sum() == 3);
        check(Arrays.equals(gates, sql.getTotalWhiteGate()));

        check(sql.updateShion() == 1 && sql.updateShion() == 2);

        // Nothing is saved when any part of it can't be.
        check(!sql.add("Ad", member, Map.of("CS5", 1, "NoSuchColumn", 1)));
        check(sql.getAd(member)[0] == 3);

        // Opening it again keeps what is there.
        sql.close();
        sql = new SQL(file.getPath());
        check(sql.getPoints(member) == 10 && sql.updateShion() == 3);
        sql.close();

        try {
            new SQL(new File(file, "missing.db").getPath());
        } catch (IllegalStateException expected) {
            System.out.println("OK");
            return;
        }
        throw new AssertionError("an unusable database was accepted");
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
}
