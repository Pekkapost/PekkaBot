package commands.whitegate;

import manager.EmbedManager;
import manager.SQLManager;
import framework.command.Command;
import framework.command.CommandEvent;

public class WgTotal extends Command {
    public WgTotal() {
        this.name = "WGTotal";
        this.aliases = new String[]{"TotalWG","WGT"};
        this.help = "See everyone's White Gate results";
    }
    @Override
    protected void execute(CommandEvent event) {
        event.replyBox(EmbedManager.whiteGateTotal(SQLManager.getTotalWhiteGate()));
    }
}
