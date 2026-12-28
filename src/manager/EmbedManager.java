package manager;

import commands.ad.utility.PingAd;
import commands.whitegate.utility.PingWG;
import framework.command.Command;
import framework.command.CommandEvent;

import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.components.actionrow.ActionRow;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.components.container.ContainerChildComponent;
import net.dv8tion.jda.api.components.separator.Separator;
import net.dv8tion.jda.api.components.textdisplay.TextDisplay;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.utils.MarkdownSanitizer;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Centralised builders for the bot's embeds and its boxes with buttons.
 *
 * Embeds are sent from here, so callers stay one-liners. Boxes (Discord's
 * Components V2 containers) are returned, because the same box goes out as a
 * reply, a private answer to a button, or an edit. New canned responses go here
 * rather than in the command file so the embed style (colour, layout)
 * stays consistent across commands.
 *
 * {@link #help} is the only dynamic builder — it introspects the live
 * command registry, buckets by package name, and emits one field per
 * category. The bucket-to-display map below is the only thing to touch
 * when adding a new top-level package under {@code commands/}.
 */
public class EmbedManager {
    // Maps the bucket name (the segment right after "commands." in a command's
    // package) to the display heading shown in the help embed. The map's
    // insertion order also dictates the field order in the embed. Anything
    // not listed here falls into the trailing "Other" bucket.
    private static final Map<String, String> HELP_CATEGORY_DISPLAY = new LinkedHashMap<>();
    static {
        HELP_CATEGORY_DISPLAY.put("whitegate", "White Gate");
        HELP_CATEGORY_DISPLAY.put("ad",        "Ads");
        HELP_CATEGORY_DISPLAY.put("currency",  "Currency");
        HELP_CATEGORY_DISPLAY.put("timer",     "Timer (JST)");
        HELP_CATEGORY_DISPLAY.put("action",    "Actions");
    }
    private static final String HELP_FALLBACK_CATEGORY = "Other";

    public static void help(CommandEvent event, Collection<Command> commands) {
        LinkedHashMap<String, List<Command>> grouped = new LinkedHashMap<>();
        for (String display : HELP_CATEGORY_DISPLAY.values()) grouped.put(display, new ArrayList<>());
        grouped.put(HELP_FALLBACK_CATEGORY, new ArrayList<>());

        for (Command cmd : commands) {
            if (cmd.hidden || cmd.ownerCommand) continue;
            String[] parts = cmd.getClass().getPackage().getName().split("\\.");
            String bucket = parts.length >= 2 ? parts[1] : "";
            String display = HELP_CATEGORY_DISPLAY.getOrDefault(bucket, HELP_FALLBACK_CATEGORY);
            grouped.get(display).add(cmd);
        }

        EmbedBuilder builder = new EmbedBuilder();
        builder.setColor(Color.PINK);
        builder.setTitle("PekkaBot Commands");
        for (Map.Entry<String, List<Command>> entry : grouped.entrySet()) {
            List<Command> bucket = entry.getValue();
            if (bucket.isEmpty()) continue;
            bucket.sort(Comparator.comparing(c -> c.name.toLowerCase()));
            StringBuilder body = new StringBuilder();
            for (Command cmd : bucket) {
                String h = cmd.help.isEmpty() ? "—" : cmd.help;
                body.append("`").append(cmd.name).append("` — ").append(h).append("\n");
            }
            builder.addField(entry.getKey(), body.toString().stripTrailing(), false);
        }
        event.replyEmbeds(builder.build());
    }

    public static void chronos(CommandEvent event, User author, int points) {
        EmbedBuilder builder = new EmbedBuilder();
        builder.setColor(Color.PINK);
        builder.setDescription("You have " + points + " <:chronos:540404637581443095>");
        builder.setAuthor(author.getName(), author.getEffectiveAvatarUrl(), author.getEffectiveAvatarUrl());
        event.replyEmbeds(builder.build());
    }

    public static void dango(CommandEvent event) {
        EmbedBuilder builder = new EmbedBuilder();
        builder.setColor(Color.PINK);
        builder.setTitle("This is a smol little dango");
        builder.setDescription("It likes to bounce around");
        builder.setThumbnail("https://cdn.discordapp.com/avatars/218781547854168064/68474a1b67a8e27f5fafe296815771fe.png");
        event.replyEmbeds(builder.build());
    }

    // First part of the button ids that discord.ButtonRespond handles. Changing
    // one breaks the buttons on messages that are already posted.
    public static final String WHITE_GATE_BUTTON = "whitegate";
    public static final String UNDO_RUN_BUTTON = "undorun";
    public static final String UNDO_ADS_BUTTON = "undoads";

    // The White Gate steps with their choices, in the order of the arrays from SQL:
    // first how often each was passed, then how often each was lost. Varuo can't be lost.
    private static final String[][] WHITE_GATE_STEPS = {
            {"Entrance", "Drawer", "Window", "Bed"},
            {"Area", "Lake", "Plant"},
            {"Side", "Left", "Middle", "Right"},
            {"Path", "Boat", "Door"},
            {"End", "Element", "Balloon", "Well", "Varuo"},
    };
    private static final int WHITE_GATE_CHOICES = 14;

    private static Container box(ContainerChildComponent first, ContainerChildComponent... more) {
        return Container.of(first, more).withAccentColor(Color.PINK);
    }

    private static Container box(String title, String text) {
        return box(TextDisplay.of("### " + title + "\n" + text));
    }

    public static Container whiteGate(User member, int[] counts) {
        return whiteGate(MarkdownSanitizer.escape(member.getName()) + "'s White Gates", counts,
                Button.secondary(WHITE_GATE_BUTTON + ":everyone", "Everyone"));
    }

    public static Container whiteGateTotal(int[] counts) {
        return whiteGate("Everyone's White Gates", counts,
                Button.secondary(WHITE_GATE_BUTTON + ":mine", "Mine"));
    }

    private static Container whiteGate(String title, int[] counts, Button other) {
        int runs = 0;
        int wins = 0;
        int choice = 0;
        StringBuilder steps = new StringBuilder();
        for (String[] step : WHITE_GATE_STEPS) {
            StringJoiner line = new StringJoiner(" · ");
            for (int i = 1; i < step.length; i++, choice++) {
                boolean canLose = choice < WHITE_GATE_CHOICES - 1;
                int passed = counts[choice];
                int lost = canLose ? counts[WHITE_GATE_CHOICES + choice] : 0;
                line.add(step[i] + " " + passed + (canLose ? "/" + lost : ""));
                if (step == WHITE_GATE_STEPS[0]) runs += passed + lost;
                if (step == WHITE_GATE_STEPS[WHITE_GATE_STEPS.length - 1]) wins += passed;
            }
            steps.append("**").append(step[0]).append("**\n").append(line).append("\n");
        }
        ActionRow buttons = ActionRow.of(other, Button.secondary(WHITE_GATE_BUTTON + ":log", "How To Log"));
        if (runs == 0) return box(TextDisplay.of("### " + title + "\nNo runs logged yet."), buttons);
        return box(
                TextDisplay.of("### " + title + "\n" + wins + (wins == 1 ? " win" : " wins")
                        + " in " + runs + (runs == 1 ? " run" : " runs")),
                Separator.createDivider(Separator.Spacing.SMALL),
                TextDisplay.of(steps + "-# Passed / lost at each step."),
                buttons);
    }

    public static Container howToLog(User bot) {
        return box("How to log a White Gate run", "Mention me with one word per step:\n"
                + bot.getAsMention() + " drawer lake left boat well win\n"
                + "- Stop at the step where you lost.\n"
                + "- Add `win` if you won.");
    }

    /** The reply to a logged run, with Undo for the member who logged it. */
    public static Container runSaved(String memberId, String[] run) {
        String last = columnName(run[run.length - 1]);
        return box(
                TextDisplay.of("### White Gate run saved\n" + route(run) + "\n-# "
                        + (PingWG.isWin(run) ? "You won." : "Lost at " + last + ".")),
                ActionRow.of(Button.secondary(
                        UNDO_RUN_BUTTON + ":" + memberId + ":" + PingWG.text(run), "Undo")));
    }

    public static Container runUndone(String[] run) {
        return box("White Gate run undone", route(run) + "\n-# It's no longer in your stats.");
    }

    // "Drawer › Lake › **Left ❌**", first step first.
    private static String route(String[] run) {
        StringJoiner route = new StringJoiner(" › ");
        for (int i = 0; i < run.length - 1; i++) route.add(columnName(run[i]));
        String last = columnName(run[run.length - 1]);
        return route.add("**" + last + (PingWG.isWin(run) ? " ✅" : " ❌") + "**").toString();
    }

    // "boatF" → "Boat"
    private static String columnName(String column) {
        String name = column.endsWith("F") ? column.substring(0, column.length() - 1) : column;
        return name.substring(0, 1).toUpperCase() + name.substring(1);
    }

    /** The reply to logged ads, with Undo for the member who logged them. */
    public static Container adsSaved(String memberId, String ads) {
        return box(
                TextDisplay.of("### " + adCount(ads) + " saved\n" + adList(ads)),
                ActionRow.of(Button.secondary(UNDO_ADS_BUTTON + ":" + memberId + ":" + ads, "Undo")));
    }

    public static Container adsUndone(String ads) {
        return box(adCount(ads) + " undone", adList(ads)
                + "\n-# " + (ads.length() == 1 ? "It's" : "They're") + " no longer in your stats.");
    }

    private static String adCount(String ads) {
        return ads.length() == 1 ? "1 ad" : ads.length() + " ads";
    }

    private static String adList(String ads) {
        StringJoiner list = new StringJoiner(" · ");
        PingAd.amounts(ads).forEach((column, amount) -> list.add("**" + amount + "×** " + switch (column) {
            case "CS5" -> "5 <:chronos:540404637581443095>";
            case "CS10" -> "10 <:chronos:540404637581443095>";
            case "CS20" -> "20 <:chronos:540404637581443095>";
            case "Green" -> "G Key";
            default -> "R Key";
        }));
        return list.toString();
    }

    public static void time(CommandEvent event, String title, String times) {
        event.replyBox(box(title, times));
    }

    public static void ad(CommandEvent event, User author, int[] temp) {
        if (temp.length == 5) {
            EmbedBuilder builder = new EmbedBuilder();
            builder.setColor(Color.PINK);
            builder.setTitle(author.getName() + "'s Ad Results");
            builder.addField("5 <:chronos:540404637581443095>",  String.valueOf(temp[0]), true);
            builder.addField("10 <:chronos:540404637581443095>", String.valueOf(temp[1]), true);
            builder.addField("20 <:chronos:540404637581443095>", String.valueOf(temp[2]), true);
            builder.addField("G Key", String.valueOf(temp[3]), true);
            builder.addField("R Key", String.valueOf(temp[4]), true);
            builder.setAuthor(author.getName(), author.getEffectiveAvatarUrl(), author.getEffectiveAvatarUrl());
            event.replyEmbeds(builder.build());
        }
    }

    public static void action(CommandEvent event, User author, String url, String message) {
        EmbedBuilder builder = new EmbedBuilder();
        builder.setColor(Color.PINK);
        builder.setDescription(message);
        builder.setImage(url);
        builder.setAuthor(author.getName(), author.getEffectiveAvatarUrl(), author.getEffectiveAvatarUrl());
        event.replyEmbeds(builder.build());
    }

    public static void lookingfor(CommandEvent event, User author, String url, String title) {
        EmbedBuilder builder = new EmbedBuilder();
        builder.setColor(Color.PINK);
        builder.setTitle(title);
        builder.setImage(url);
        builder.setAuthor(author.getName(), author.getEffectiveAvatarUrl(), author.getEffectiveAvatarUrl());
        event.replyEmbeds(builder.build());
    }
}
