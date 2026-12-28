package manager;

import commands.ad.utility.PingAd;
import commands.whitegate.utility.PingWG;
import discord.ButtonRespond;
import manager.utility.SQL;

import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.components.buttons.Button;
import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.interactions.components.buttons.ButtonInteraction;
import net.dv8tion.jda.api.utils.messages.MessageCreateBuilder;

import java.io.File;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Self-check on a temporary database, with stand-ins for Discord: run its main
 * method; it throws if a receipt, the stats or a button press goes wrong.
 */
public class ButtonsTest {
    private static final String MEMBER = "218781547854168064";
    private static final String OTHER = "379513566711119872";
    // What the last press sent to Discord.
    private static final List<String> sent = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        File file = File.createTempFile("PekkaBotTest", ".db");
        file.deleteOnExit();
        SQLManager.sql = new SQL(file.getPath());

        has(EmbedManager.whiteGate(user(MEMBER), new int[27]), "No runs logged yet");

        String[] lost = log("drawer lake left boat");
        Container receipt = EmbedManager.runSaved(MEMBER, lost);
        has(receipt, "Drawer › Lake › Left › **Boat ❌**", "Lost at Boat.");
        String[] won = log("window plant right door varuo");
        has(EmbedManager.runSaved(MEMBER, won), "**Varuo ✅**", "You won.");

        Container stats = EmbedManager.whiteGate(user(MEMBER), SQLManager.getWhiteGate(MEMBER));
        has(stats, "1 win in 2 runs", "Drawer 1/0 · Window 1/0 · Bed 0/0", "Boat 0/1 · Door 1/0",
                "Element 0/0 · Balloon 0/0 · Well 0/0 · Varuo 1\\n", "Everyone", "How To Log");

        // Only the member can undo, and a second press changes nothing.
        String undo = buttonId(receipt);
        press("10", undo, OTHER);
        check(sent.toString().contains("Only the person who logged this") && total() == 9);
        press("10", undo, MEMBER);
        check(sent.toString().contains("White Gate run undone") && total() == 5);
        press("10", undo, MEMBER);
        check(total() == 5);
        has(EmbedManager.whiteGate(user(MEMBER), SQLManager.getWhiteGate(MEMBER)), "1 win in 1 run");

        String ads = PingAd.parse("5 5 10 g".repeat(5));
        check(SQLManager.updateAd(MEMBER, PingAd.amounts(ads)));
        has(EmbedManager.adsSaved(MEMBER, ads), "20 ads saved", "**10×** 5 <:chronos:", "**5×** G Key");
        press("11", buttonId(EmbedManager.adsSaved(MEMBER, ads)), MEMBER);
        check(Arrays.stream(SQLManager.getAd(MEMBER)).sum() == 0);
        has(EmbedManager.adsSaved(MEMBER, "r"), "1 ad saved");

        press("12", EmbedManager.WHITE_GATE_BUTTON + ":everyone", OTHER);
        check(sent.toString().contains("Everyone's White Gates") && sent.toString().contains("setEphemeral[true]"));
        press("12", EmbedManager.WHITE_GATE_BUTTON + ":mine", OTHER);
        check(sent.toString().contains("No runs logged yet"));
        press("12", EmbedManager.WHITE_GATE_BUTTON + ":log", OTHER);
        check(sent.toString().contains("How to log"));

        // A press that can't be saved says so and leaves the receipt as it is.
        SQLManager.close();
        press("13", undo, MEMBER);
        check(sent.toString().contains("Not undone") && !sent.toString().contains("editOriginalComponents"));
        System.out.println("OK");
    }

    private static String[] log(String message) {
        String[] run = PingWG.parse(message);
        check(SQLManager.updateWhiteGate(MEMBER, PingWG.amounts(run)));
        return run;
    }

    private static int total() { return Arrays.stream(SQLManager.getWhiteGate(MEMBER)).sum(); }

    /** Builds the message as it would go to Discord, so JDA checks its limits too. */
    private static void has(Container box, String... expected) {
        String json = new MessageCreateBuilder().useComponentsV2().setComponents(box).build().toData().toString();
        for (String part : expected) if (!json.contains(part)) throw new AssertionError(part + " is not in " + json);
    }

    private static String buttonId(Container receipt) {
        return receipt.getComponents().stream()
                .filter(part -> part.getType() == net.dv8tion.jda.api.components.Component.Type.ACTION_ROW)
                .map(part -> ((Button) part.asActionRow().getComponents().get(0)).getCustomId())
                .findFirst().orElseThrow();
    }

    private static void press(String messageId, String buttonId, String userId) {
        sent.clear();
        ButtonInteraction press = standIn(ButtonInteraction.class, messageId, buttonId, userId);
        new ButtonRespond().onButtonInteraction(
                new ButtonInteractionEvent(standIn(JDA.class, messageId, buttonId, userId), 0, press));
    }

    private static User user(String id) { return standIn(User.class, "", "", id); }

    /** Answers questions about the press, and records everything else as sent. */
    private static <T> T standIn(Class<T> type, String messageId, String buttonId, String userId) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "getComponentId", "getCustomId": return buttonId;
                case "getMessageIdLong": return Long.parseLong(messageId);
                case "getId": return userId;
                case "getName": return "member";
                case "getAsMention": return "<@1>";
            }
            if (args != null) sent.add(method.getName() + Arrays.deepToString(args));
            Class<?> result = method.getReturnType();
            if (!result.isInterface()) return null;
            // Chained calls return the same kind of action, which only the proxy knows.
            return result.isInstance(proxy) ? proxy : standIn(result, messageId, buttonId, userId);
        }));
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError(sent.toString());
    }
}
