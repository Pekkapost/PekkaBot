package commands.currency;

import util.Resources;
import manager.SQLManager;
import framework.command.Command;
import framework.command.CommandEvent;

public class Shion extends Command {
    public Shion() {
        this.name = "shion";
        this.help = "Add one to the Shion counter";
    }
    @Override
    protected void execute(CommandEvent event) {
        int count = SQLManager.updateShion();
        if (count == 0) {
            event.reply("I couldn't count that one. Please try again later.");
            return;
        }
        event.reply(count + " Shions have been shioned " + Resources.shion);
    }
}
