package commands.timer;

import commands.timer.utility.TimerManager;
import framework.command.Command;
import framework.command.CommandEvent;
import manager.EmbedManager;


public class TimeCat extends Command {
    public TimeCat() {
        this.name = "TimeCat";
        this.aliases = new String[]{"CatTime"};
        this.help = "See when Langelo and Peasuke next appear";
    }
    @Override
    protected void execute(CommandEvent event) {
        EmbedManager.time(event, "Cats", TimerManager.checkCat1() + "\n" + TimerManager.checkCat2());
    }
}
