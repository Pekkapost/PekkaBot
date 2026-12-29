package commands.timer;

import commands.timer.utility.TimerManager;
import framework.command.Command;
import framework.command.CommandEvent;
import manager.EmbedManager;

public class TimeReset extends Command {
    public TimeReset() {
        this.name = "Time";
        this.aliases = new String[]{"TimeReset", "ResetTime"};
        this.help = "See when the next ticket reset is";
    }
    @Override
    protected void execute(CommandEvent event) {
        EmbedManager.time(event, "Ticket Reset", TimerManager.checkTime());
    }
}
