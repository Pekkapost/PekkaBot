package commands.other;

import util.Resources;
import framework.command.Command;
import framework.command.CommandEvent;

public class AddMe extends Command {
    public AddMe() {
        this.name = "AddMe";
        this.help = "Get a link to add the bot to a server";
    }
    @Override
    protected void execute(CommandEvent event) {
        event.reply(Resources.addME);
    }
}
