package commands.whitegate.utility;

/** Self-check without a test library: run its main method; it throws if a message is misread. */
public class PingWGTest {
    public static void main(String[] args) {
        check(" drawer lake left boat well win", "drawer lake left boat well");
        check(" window, pond, center, door, balloon", "window lake middle door balloonF");
        check("bed plant right boat element won!", "bed plant right boat element");
        check("bed plant right boat element lost", "bed plant right boat elementF");
        check("drawer lake left boat varuo", "drawer lake left boat varuo");
        check("Drawer - Lake - Left".toLowerCase(), "drawer lake leftF");
        check("win well boat left lake drawer", "drawer lake left boat well");
        check("bed", "bedF");
        for (String chat : new String[]{
                "", " ", "win", "i'm off to bed", "the embed is broken", "windows update again",
                "bed time", "drawer laek left", "drawer left boat well win", "drawer lake plant",
                "drawer lake win", "drawer lake left boat well win lost", "lake left boat well win"}) {
            check(chat, null);
        }
        if (!PingWG.looksLikeRun(" drawer laek left")) throw new AssertionError("typo gets no reply");
        if (PingWG.looksLikeRun("i'm off to bed")) throw new AssertionError("chat gets a reply");
        // Undo reads a run back from its text, so it has to come out the same.
        for (String message : new String[]{"bed", "window lake", "drawer lake left boat well",
                "drawer lake left boat well win", "drawer lake left boat varuo"}) {
            String[] run = PingWG.parse(message);
            check(PingWG.text(run), String.join(" ", run));
        }
        System.out.println("OK");
    }

    private static void check(String message, String expected) {
        String[] run = PingWG.parse(message);
        String actual = run == null ? null : String.join(" ", run);
        if (!java.util.Objects.equals(actual, expected)) {
            throw new AssertionError("\"" + message + "\" gave: " + actual);
        }
    }
}
