package commands.action;

import manager.EmbedManager;
import framework.command.Command;
import framework.command.CommandEvent;

import net.dv8tion.jda.api.entities.User;
import net.dv8tion.jda.api.interactions.commands.OptionType;
import net.dv8tion.jda.api.interactions.commands.build.OptionData;

/** Shared body of the "do something to a user" commands; targets the caller when no user is given. */
abstract class ActionCommand extends Command {
    private final String gifUrl;

    ActionCommand(String name, String help, String gifUrl) {
        this.name = name;
        this.help = help;
        this.gifUrl = gifUrl;
        this.options = new OptionData[]{
                new OptionData(OptionType.USER, "user", "Who to " + name.toLowerCase(), false)
        };
    }

    @Override
    protected void execute(CommandEvent event) {
        User target = event.getUser("user");
        String recipient = target == null ? event.getAuthor().getId() : target.getId();
        EmbedManager.action(event, event.getAuthor(), gifUrl, "*" + name + "s* <@" + recipient + "> ");
    }
}
