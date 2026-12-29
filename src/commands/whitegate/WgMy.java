package commands.whitegate;

import manager.EmbedManager;
import manager.SQLManager;
import framework.command.Command;
import framework.command.CommandEvent;

public class WgMy extends Command {
    public WgMy() {
        this.name = "WhiteGate";
        this.aliases = new String[]{"WG","WGMy","MyWG"};
        this.slashAliases = new String[]{"wg"};
        this.help = "See your White Gate results";
    }
    @Override
    protected void execute(CommandEvent event) {
        event.replyBox(EmbedManager.whiteGate(event.getAuthor(), SQLManager.getWhiteGate(event.getAuthor().getId())));
    }
}
