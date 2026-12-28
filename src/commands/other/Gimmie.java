package commands.other;

import framework.command.Command;
import framework.command.CommandEvent;

public class Gimmie extends Command {
    public Gimmie() {
        this.name = "Gimmie";
        this.help = "Post the Gimmie emote";
    }
    @Override
    protected void execute(CommandEvent event) {
        event.reply("<a:Gimmie:468234791943143424>");
    }
}
