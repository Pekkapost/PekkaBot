import discord.Discord;
import manager.SQLManager;

/**
 * Bot entry point.
 *
 * Lives at the repo root so the bot can be launched directly via
 * {@code java -jar PekkaBot.jar} with the manifest's {@code Main-Class}
 * pointing here. Default package — no {@code package} declaration —
 * which is why this file sits outside {@code src/}.
 *
 * Responsibility is intentionally tiny: open the database, then hand off to {@link Discord},
 * which builds the JDA client and auto-discovers every registered command.
 */
public class Connection {
    public static void main(String[] args) {
        // First, so a database that can't be opened stops the bot instead of losing data.
        SQLManager.open();
        new Discord();
    }
}
