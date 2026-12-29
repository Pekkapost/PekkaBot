package discord;

import commands.ad.utility.PingAd;
import commands.whitegate.utility.PingWG;
import manager.EmbedManager;
import manager.SQLManager;

import net.dv8tion.jda.api.components.container.Container;
import net.dv8tion.jda.api.events.interaction.component.ButtonInteractionEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

import java.util.Map;

/**
 * Handles presses of the buttons {@link EmbedManager} puts under replies.
 *
 * A button's id holds everything a press needs, so buttons keep working
 * after a restart. The White Gate buttons answer only the person who
 * pressed, because the message belongs to whoever ran the command. Undo is
 * for the member who logged the receipt; {@link SQLManager#undo} makes sure
 * it counts once.
 */
public class ButtonRespond extends ListenerAdapter {
    @Override
    public void onButtonInteraction(ButtonInteractionEvent event) {
        String[] id = event.getComponentId().split(":", 3);
        switch (id[0]) {
            case EmbedManager.WHITE_GATE_BUTTON -> replyPrivately(event, switch (id[1]) {
                case "everyone" -> EmbedManager.whiteGateTotal(SQLManager.getTotalWhiteGate());
                case "mine" -> EmbedManager.whiteGate(
                        event.getUser(), SQLManager.getWhiteGate(event.getUser().getId()));
                default -> EmbedManager.howToLog(event.getJDA().getSelfUser());
            });
            case EmbedManager.UNDO_RUN_BUTTON -> {
                // Read back through the parser, so column names never come from the id.
                String[] run = PingWG.parse(id[2]);
                undo(event, id[1], "WhiteGate", PingWG.amounts(run), EmbedManager.runUndone(run));
            }
            case EmbedManager.UNDO_ADS_BUTTON -> {
                String ads = PingAd.parse(id[2]);
                undo(event, id[1], "Ad", PingAd.amounts(ads), EmbedManager.adsUndone(ads));
            }
            default -> { }
        }
    }

    private static void undo(
            ButtonInteractionEvent event, String member, String table, Map<String, Integer> amounts, Container undone) {
        if (!event.getUser().getId().equals(member)) {
            event.reply("Only the person who logged this can undo it.").setEphemeral(true).queue();
            return;
        }
        event.deferEdit().queue();
        if (SQLManager.undo(event.getMessageId(), table, member, amounts)) {
            event.getHook().editOriginalComponents(undone).useComponentsV2().queue();
        } else {
            event.getHook().sendMessage("Not undone: something went wrong on my side. Please try again later.")
                    .setEphemeral(true).queue();
        }
    }

    private static void replyPrivately(ButtonInteractionEvent event, Container box) {
        event.replyComponents(box).useComponentsV2().setEphemeral(true).queue();
    }
}
