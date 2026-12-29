package discord;

import config.BotConstants;
import manager.EmbedManager;
import manager.SQLManager;
import commands.whitegate.utility.PingWG;
import commands.ad.utility.PingAd;

import net.dv8tion.jda.api.Permission;
import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.entities.emoji.Emoji;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;

/**
 * Non-command message handler. Prefix invocations are routed by
 * {@link framework.command.CommandClient}, which listens separately.
 *
 * Two side-channels live here:
 *
 * 1. Activity tracking — every non-command guild message increments the
 *    sender's Chronos Stone count via {@link SQLManager#updatePoints}.
 * 2. Stat ingestion — when the bot is @-mentioned, the message body is
 *    parsed for white-gate or ad data by {@link PingWG} / {@link PingAd},
 *    saved, and answered with a receipt that {@link ButtonRespond} can undo.
 *
 * Whether the body is readable at all depends on configuration. With a
 * prefix set the bot holds MESSAGE_CONTENT and everything is legible; with
 * a blank prefix it holds no such intent and {@code getContentRaw()}
 * returns "" for every message Discord doesn't exempt — "the bot was
 * mentioned" being the exemption this listener lives on. Reading the body
 * outside those two cases is not merely useless, it makes JDA log a
 * warning, so the guard below is load-bearing rather than an optimisation.
 */
public class GuildMessageRespond extends ListenerAdapter {
    private static final String SAVE_FAILED = "Not saved: something went wrong on my side. Please try again later.";

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (event.getAuthor().isBot() || !event.isFromGuild()) return;

        // The body is only legible in two situations, and reading it outside
        // them makes JDA log an "attempting to access message content without
        // GatewayIntent.MESSAGE_CONTENT" warning: when the bot was mentioned
        // (Discord exempts those regardless of intent), or when a prefix is
        // configured, which is exactly when the bot holds the intent.
        User self = event.getJDA().getSelfUser();
        boolean mentioned = event.getMessage().getMentions().getUsers().contains(self);
        boolean prefixCommands = !BotConstants.prefix.isBlank();
        String message = mentioned || prefixCommands
                ? event.getMessage().getContentRaw().toLowerCase()
                : "";

        // Command invocations don't count — otherwise users could farm Chronos
        // Stones by spamming any cheap command (`p!hug`, `p!shion`, ...). Slash
        // invocations aren't messages at all, so they never reach this listener.
        if (!(prefixCommands && message.startsWith(BotConstants.prefix.toLowerCase()))) {
            SQLManager.updatePoints(event.getAuthor().getId());
        }

        if (!mentioned) return;

        // Mobile Discord sends <@!id> while desktop sends <@id>; strip both.
        message = message
                .replace("<@!" + self.getId() + ">", "")
                .replace("<@" + self.getId() + ">", "");

        String[] run = PingWG.parse(message);
        String ads = PingAd.parse(message);
        if (run != null) {
            if (!SQLManager.updateWhiteGate(event.getAuthor().getId(), PingWG.amounts(run))) {
                event.getChannel().sendMessage(SAVE_FAILED).queue();
                return;
            }
            if (run.length == 1) PingWG.addEmote(event);
            if (event.getGuild().getSelfMember().hasPermission(Permission.MESSAGE_ADD_REACTION) &&
                    event.getGuild().getSelfMember().hasPermission(Permission.MESSAGE_EXT_EMOJI)) {
                event.getMessage().addReaction(Emoji.fromCustom("ShibaHeart", 666864728110530591L, false)).queue();
            }
            event.getChannel().sendMessageComponents(EmbedManager.runSaved(event.getAuthor().getId(), run))
                    .useComponentsV2().queue();
        } else if (PingWG.looksLikeRun(message)) {
            event.getChannel().sendMessage("Not saved: I couldn't read that White Gate run. "
                    + "Use one word per step, like `drawer lake left boat well win`.").queue();
        } else if (ads != null && ads.length() > PingAd.MAX_ADS) {
            event.getChannel().sendMessage("Not saved: that's " + ads.length() + " ads, and I take up to "
                    + PingAd.MAX_ADS + " per message.").queue();
        } else if (ads != null) {
            if (!SQLManager.updateAd(event.getAuthor().getId(), PingAd.amounts(ads))) {
                event.getChannel().sendMessage(SAVE_FAILED).queue();
                return;
            }
            if (event.getGuild().getSelfMember().hasPermission(Permission.MESSAGE_ADD_REACTION) &&
                    event.getGuild().getSelfMember().hasPermission(Permission.MESSAGE_EXT_EMOJI)) {
                event.getMessage().addReaction(Emoji.fromCustom("KleeHugBomb", 783883423054823434L, false)).queue();
            }
            event.getChannel().sendMessageComponents(EmbedManager.adsSaved(event.getAuthor().getId(), ads))
                    .useComponentsV2().queue();
        }
    }
}
