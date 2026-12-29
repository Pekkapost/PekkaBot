package commands.other;

import manager.EmbedManager;
import framework.command.Command;
import framework.command.CommandEvent;

public class Dango extends Command {
    public Dango() {
        this.name = "Dango";
        this.help = "Post a little dango";
    }
    @Override
    protected void execute(CommandEvent event) {
        EmbedManager.dango(event);
    }
}
