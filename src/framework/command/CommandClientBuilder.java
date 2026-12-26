package framework.command;

import java.util.ArrayList;
import java.util.List;

/**
 * Fluent builder for {@link CommandClient}.
 *
 * Kept around for source compatibility with the archived jda-utilities
 * API the project originally used.
 */
public class CommandClientBuilder {
    private String prefix = "";
    private String ownerId = "";
    private String[] coOwnerIds = new String[0];
    private final List<Command> commands = new ArrayList<>();

    /** An empty prefix leaves the bot slash-command-only. */
    public CommandClientBuilder setPrefix(String prefix) { this.prefix = prefix; return this; }
    public CommandClientBuilder setOwnerId(String ownerId) { this.ownerId = ownerId; return this; }
    public CommandClientBuilder setCoOwnerIds(String... coOwnerIds) { this.coOwnerIds = coOwnerIds; return this; }
    public CommandClientBuilder addCommands(Command... cmds) {
        for (Command c : cmds) commands.add(c);
        return this;
    }

    public CommandClient build() {
        return new CommandClient(prefix, ownerId, coOwnerIds, commands);
    }
}
