package commands.whitegate.utility;

import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Parses a White Gate result message posted by @-mentioning the bot.
 *
 * A full result walks 5 layers of the WG tree:
 * <pre>
 *   Layer 1 (entrance):    drawer / window / bed
 *   Layer 2 (area):        lake (or pond) / plant
 *   Layer 3 (position):    left / middle (or center) / right
 *   Layer 4 (path):        boat / door
 *   Layer 5 (destination): element / balloon / well / varuo
 * </pre>
 * A run that stops early lost at its last layer: every layer before it is
 * recorded as a success ({@code "lake"}) and the last one as a failure
 * ({@code "lakeF"}). A layer-5 run is a loss unless it says "win"; varuo
 * always wins. A run that dies at the entrance also gets a Shion_point reaction.
 *
 * Only messages made up entirely of these words count, so ordinary chat that
 * happens to contain "bed" or "window" isn't recorded.
 */
public class PingWG {
    // One entry per layer, in order. Each name is also a WhiteGate column.
    private static final List<List<String>> LAYERS = List.of(
            List.of("drawer", "window", "bed"),
            List.of("lake", "plant"),
            List.of("left", "middle", "right"),
            List.of("boat", "door"),
            List.of("element", "balloon", "well", "varuo"));
    private static final List<String> WIN = List.of("win", "won");
    private static final List<String> LOSS = List.of("lose", "lost", "loss", "fail", "failed");

    public static void addEmote(MessageReceivedEvent event) {
        if (event.getGuild().getSelfMember().hasPermission(Permission.MESSAGE_ADD_REACTION) &&
                event.getGuild().getSelfMember().hasPermission(Permission.MESSAGE_EXT_EMOJI)) {
            event.getMessage().addReaction(Emoji.fromCustom("Shion_point", 778018004075937803L, false)).queue();
        }
    }

    private static String[] words(String message) {
        return message.strip().replaceFirst("^[^\\p{L}\\p{N}]+", "").split("[^\\p{L}\\p{N}']+");
    }

    /** True if the message starts like a run, so a rejected one deserves a reply. */
    public static boolean looksLikeRun(String message) {
        String[] words = words(message);
        return words.length > 1 && LAYERS.get(0).contains(words[0]);
    }

    /**
     * The columns to add one to, first layer first, or null if the message
     * isn't a clear run: an unknown word, two words for the same layer, a
     * skipped layer, or a win or loss that contradicts how far the run got.
     */
    public static String[] parse(String message) {
        String[] path = new String[LAYERS.size()];
        boolean win = false, loss = false;
        for (String word : words(message)) {
            if (WIN.contains(word)) { win = true; continue; }
            if (LOSS.contains(word)) { loss = true; continue; }
            String name = word.equals("pond") ? "lake" : word.equals("center") ? "middle" : word;
            int layer = 0;
            while (layer < LAYERS.size() && !LAYERS.get(layer).contains(name)) layer++;
            if (layer == LAYERS.size() || path[layer] != null) return null;
            path[layer] = name;
        }
        int depth = 0;
        while (depth < path.length && path[depth] != null) depth++;
        for (int i = depth; i < path.length; i++) if (path[i] != null) return null;

        boolean finished = depth == path.length;
        boolean varuo = finished && path[depth - 1].equals("varuo");
        if (depth == 0 || (win && loss) || (win && !finished) || (loss && varuo)) return null;

        if (!win && !varuo) path[depth - 1] += "F";
        return Arrays.copyOf(path, depth);
    }

    /** The columns of a run from {@link #parse}, each with the one to add to it. */
    public static Map<String, Integer> amounts(String[] run) {
        return Arrays.stream(run).collect(Collectors.toMap(column -> column, column -> 1));
    }

    public static boolean isWin(String[] run) {
        return !run[run.length - 1].endsWith("F");
    }

    /** The run as a message that {@link #parse} reads back the same way. */
    public static String text(String[] run) {
        String text = String.join(" ", run);
        return isWin(run) ? text + (text.endsWith("varuo") ? "" : " win") : text.substring(0, text.length() - 1);
    }
}
