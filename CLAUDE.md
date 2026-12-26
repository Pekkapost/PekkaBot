# PekkaBot

Discord bot in Java 17 and JDA for an Another Eden server. `README.md` covers setup and commands. Read the matching section of `DESIGN.md` before writing code; it is the style guide.

This is a separate bot from PekkaBot2 (Python), with its own Discord account and repo.

## Rules

- **Never run the bot to test it.** The live copy runs on a VM with the same account, and two copies would both answer.
- **Keep the token private.** Don't open, print, copy or commit `config/BotConstants.java`. The README lists its fields. A built jar contains the token too.
- **Leave `data/` alone.** `PekkaBot.db` holds live member data. `src/manager/utility/SQL.java` shows its tables. When they change, keep existing databases working.
- This repo is public. Keep IP addresses, usernames and server details out of it.

## Working here

- Make sure the whole bot compiles before committing. There is no Gradle or Maven, so use `javac --release 17 -cp 'libs/*'` with a placeholder `BotConstants` in a temporary folder. `.claude/hooks/compile-check.sh` does this after each edit, but only in sessions started in this folder, not in cloud project threads.
- New commands load by themselves. Extend `Command` under `src/commands/<feature>/` and don't add a registration list.
- Every command must reply through `CommandEvent`, or slash users are left at "thinking…".
- Tests are plain classes under `test/` with a `main` that throws on failure. After compiling `src` and `test` together, run each `*Test` class. They don't connect to Discord, so say what you couldn't test.
- When a library changes, update the jar in `libs/`, `config/libs.txt` and the README together.
- `/deploy-bot` puts `main` on the VM. Only the person starts it.
