package framework.command;

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.events.session.ReadyEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.interactions.InteractionContextType;
import net.dv8tion.jda.api.interactions.commands.DefaultMemberPermissions;
import net.dv8tion.jda.api.interactions.commands.build.Commands;
import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Command registrar and dispatcher, serving both invocation styles.
 *
 * Holds the registered command list (built by {@link CommandClientBuilder},
 * populated from {@link util.CommandLoader#discover}), pushes it to Discord
 * on {@code READY}, and routes each incoming invocation to its handler
 * after gating on {@code ownerCommand}. A command is reached either as
 * {@code /name} (always) or as {@code <prefix>name} (only when a prefix is
 * configured); both end up in the same {@code execute}, told apart only by
 * the {@link CommandSource} behind the {@link CommandEvent}.
 *
 * An empty prefix disables the message path outright, which is the
 * supported configuration when the MESSAGE_CONTENT intent isn't available
 * — see {@link discord.Discord}.
 *
 * Only a command's {@code name} becomes a slash command, lowercased because
 * Discord rejects anything else. Discord has no alias concept, so registering
 * {@code aliases} too would list the same command several times in the picker;
 * they work with the prefix only, apart from the few in {@code slashAliases}.
 *
 * The {@code commandList} field is kept separate from the name-keyed
 * {@code commands} map so the help embed can iterate commands
 * deterministically — iterating the map's values would yield duplicates,
 * once per alias.
 */
public class CommandClient extends ListenerAdapter {
    private static final Logger logger = LoggerFactory.getLogger(CommandClient.class);

    // Discord rejects a description that is empty or over 100 characters.
    private static final int MAX_DESCRIPTION_LENGTH = 100;

    private final Map<String, Command> commands = new HashMap<>();
    // Separate registration-ordered list so the help command can iterate
    // commands deterministically. The `commands` map is keyed by name and
    // alias, so iterating its values would yield duplicates.
    private final List<Command> commandList;
    private final String prefix;
    private final String ownerId;
    private final Set<String> coOwnerIds;

    public CommandClient(String prefix, String ownerId, String[] coOwnerIds, List<Command> commandList) {
        this.prefix = prefix == null ? "" : prefix.toLowerCase();
        this.ownerId = ownerId;
        this.coOwnerIds = new HashSet<>();
        for (String id : coOwnerIds) this.coOwnerIds.add(id);
        this.commandList = List.copyOf(commandList);
        for (Command cmd : this.commandList) {
            register(cmd.name, cmd);
            for (String alias : cmd.aliases) register(alias, cmd);
        }
    }

    // Discord 400s the whole registration batch on a duplicate name, which
    // would take every command down — log and keep the first binding instead.
    private void register(String name, Command cmd) {
        String key = name.toLowerCase();
        Command existing = commands.putIfAbsent(key, cmd);
        if (existing != null && existing != cmd) {
            logger.error("Duplicate command name '{}': {} collides with {}, ignoring the latter",
                    key, existing.getClass().getName(), cmd.getClass().getName());
        }
    }

    public List<Command> getCommands() {
        return commandList;
    }

    /**
     * The exact command list sent to Discord on {@code READY}.
     *
     * Separate from {@link #onReady} so it can be built and inspected
     * without a gateway connection — what Discord is told about each
     * command's permissions is otherwise only observable in a live guild.
     */
    List<SlashCommandData> payload() {
        List<SlashCommandData> payload = new ArrayList<>();
        for (Map.Entry<String, Command> entry : commands.entrySet()) {
            String name = entry.getKey();
            Command cmd = entry.getValue();
            if (!name.equals(cmd.name.toLowerCase()) && !List.of(cmd.slashAliases).contains(name)) continue;
            SlashCommandData data = Commands.slash(name, description(cmd))
                    // The bot only ever operated in guilds — the old dispatcher
                    // dropped non-guild messages outright, and commands reach for
                    // getGuild() freely, which is null in a DM.
                    .setContexts(InteractionContextType.GUILD)
                    .addOptions(cmd.options);
            if (cmd.ownerCommand) {
                // Hides owner-only commands from the picker for everyone but
                // guild admins. The runtime owner check below is still the real
                // gate — this is presentation only.
                data.setDefaultPermissions(DefaultMemberPermissions.DISABLED);
            }
            payload.add(data);
        }
        return payload;
    }

    @Override
    public void onReady(ReadyEvent event) {
        List<SlashCommandData> payload = payload();
        logger.info("Registering {} slash commands", payload.size());
        event.getJDA().updateCommands().addCommands(payload).queue(
                registered -> logger.info("Registered {} slash commands", registered.size()),
                // Overwhelmingly this is a guild that authorised the bot with the
                // `bot` scope alone: commands then register nowhere and the picker
                // stays empty, with nothing about the failure mentioning scopes.
                error -> logger.error("Failed to register slash commands. If this is a "
                        + "permissions error, the bot was most likely invited without the "
                        + "applications.commands scope — re-invite it with the URL from "
                        + "the AddMe command.", error));
    }

    @Override
    public void onSlashCommandInteraction(SlashCommandInteractionEvent event) {
        Command command = commands.get(event.getName());
        if (command == null) return;

        String authorId = event.getUser().getId();
        if (command.ownerCommand && !ownerId.equals(authorId) && !coOwnerIds.contains(authorId)) {
            event.reply("That command is owner-only.").setEphemeral(true).queue();
            return;
        }

        // Deferring first turns the 3-second interaction deadline into 15
        // minutes. Every command must then produce output through the
        // hook, or the interaction shows "thinking…" forever.
        event.deferReply().queue();
        command.execute(new CommandEvent(new InteractionSource(event), this));
    }

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        // Empty prefix means the bot never asked for MESSAGE_CONTENT, so the
        // body would be blank anyway — and reading it would make JDA warn.
        if (prefix.isEmpty()) return;
        if (event.getAuthor().isBot()) return;
        if (!event.isFromGuild()) return;

        String content = event.getMessage().getContentRaw();
        if (!content.toLowerCase().startsWith(prefix)) return;

        String withoutPrefix = content.substring(prefix.length()).trim();
        if (withoutPrefix.isEmpty()) return;
        String[] parts = withoutPrefix.split("\\s+", 2);
        String args = parts.length > 1 ? parts[1] : "";

        Command command = commands.get(parts[0].toLowerCase());
        if (command == null) return;

        // Silent on refusal, unlike the slash path: there's no interaction
        // waiting on an answer, and a mistyped owner command shouldn't tell
        // the channel that an owner command exists.
        String authorId = event.getAuthor().getId();
        if (command.ownerCommand && !ownerId.equals(authorId) && !coOwnerIds.contains(authorId)) return;

        command.execute(new CommandEvent(new MessageSource(event, command, args), this));
    }

    // Discord shows this verbatim in the command picker, where custom-emoji
    // markup would render as raw "<:Name:id>" text — strip it back to the
    // emoji's name. Commands with no help text fall back to their own name.
    private static String description(Command cmd) {
        String text = cmd.help.replaceAll("<a?:(\\w+):\\d+>", "$1").trim();
        if (text.isEmpty()) text = cmd.name;
        if (text.length() > MAX_DESCRIPTION_LENGTH) text = text.substring(0, MAX_DESCRIPTION_LENGTH);
        return text;
    }
}
