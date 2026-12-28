package framework.command;

import util.CommandLoader;

import net.dv8tion.jda.api.interactions.commands.build.SlashCommandData;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Self-check without a test library: run its main method; it throws if Discord would get a wrong command list. */
public class CommandClientTest {
    public static void main(String[] args) {
        List<Command> commands = CommandLoader.discover();
        List<SlashCommandData> payload = new CommandClient("p!", "0", new String[0], commands).payload();

        Set<String> names = payload.stream().map(SlashCommandData::getName).collect(Collectors.toSet());
        // Members know /help and /wg, so those two stay beside the main names.
        Set<String> kept = Set.of("help", "wg");
        check(payload.size() == commands.size() + kept.size() && names.size() == payload.size(), "names: " + names);
        check(names.containsAll(kept), "/help and /wg stay: " + names);
        for (Command command : commands) check(names.contains(command.name.toLowerCase()), command.name + " is missing");
        for (Command command : commands) {
            for (String alias : command.aliases) {
                check(names.contains(alias.toLowerCase()) == kept.contains(alias.toLowerCase()), "short name " + alias);
            }
        }
        for (SlashCommandData data : payload) {
            check(data.getDescription().contains(" "), data.getName() + " says too little");
            check(!data.getDescription().contains("<"), data.getName() + " shows raw emote markup");
        }
        System.out.println("OK");
    }

    private static void check(boolean ok, String problem) {
        if (!ok) throw new AssertionError(problem);
    }
}
