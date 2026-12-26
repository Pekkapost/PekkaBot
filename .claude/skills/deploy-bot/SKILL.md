---
name: deploy-bot
description: Build PekkaBot from the latest main, put it on its VM and restart it
disable-model-invocation: true
---

# Deploy PekkaBot

Build the latest `main` on GitHub and swap it in on the VM. The person typing `/deploy-bot` is the go-ahead for one deploy of what is on `main`. Open pull requests and local changes are not included.

This only works on the person's own PC, on their home network, where `ssh pekkabot-vm` is set up and `config/BotConstants.java` exists. In a cloud session, say so and stop.

## Rules

- The VM has no git checkout, only `~/PekkaBot/PekkaBot.jar` and the live `~/PekkaBot/data/PekkaBot.db`. Never copy a database to the VM or overwrite the live one.
- Never print `config/BotConstants.java` or the database. The jar contains the token, so never upload it anywhere but the VM, and delete the PC copy when done.
- On the VM, sudo works only for starting, stopping and restarting the bot services. If something else needs sudo, give the person the command to run. Never look for a password.
- Never start the bot on the PC, not even to test. The VM copy uses the same account.

Run the steps in Bash from the repo root. Shell variables may not carry over between commands, so fill in the real values.

## Steps

1. Check the connection: `ssh -o BatchMode=yes -o ConnectTimeout=10 pekkabot-vm true`. If it fails, stop and say the VM can't be reached.

2. Find out what would change. Run `git fetch origin main`, then read the commit of the running jar:

   ```bash
   ssh -o BatchMode=yes pekkabot-vm "python3 -c \"import zipfile; print(zipfile.ZipFile('PekkaBot/PekkaBot.jar').read('META-INF/MANIFEST.MF').decode())\""
   ```

   - `Git-Commit` equals `origin/main`: say the bot is already up to date and stop, without a restart.
   - No `Git-Commit` line: the jar was built before this skill existed, so its version is unknown. Say so and carry on.
   - Otherwise list the new commits with `git log --oneline <Git-Commit>..origin/main`.

3. Build into a new temporary folder and note its path:

   ```bash
   build=$(mktemp -d) && echo "$build" && bash .claude/skills/deploy-bot/build-jar.sh origin/main "$build/PekkaBot.jar"
   ```

   If this fails, stop. Nothing on the VM has changed.

4. Copy it over under a new name: `scp -o BatchMode=yes <build>/PekkaBot.jar pekkabot-vm:PekkaBot/PekkaBot.jar.new`

5. Stop the bot, back up the jar and database, swap and start. Use one timestamp such as `20261226-1430` for `<stamp>`:

   ```bash
   ssh -o BatchMode=yes pekkabot-vm 'cd ~/PekkaBot && sudo -n systemctl stop pekkabot && cp -p PekkaBot.jar PekkaBot.jar.bak-<stamp> && cp -p data/PekkaBot.db data/PekkaBot.db.bak-<stamp> && mv PekkaBot.jar.new PekkaBot.jar; sudo -n systemctl start pekkabot; ls -l PekkaBot.jar*'
   ```

   The start runs even if a backup fails, so the bot isn't left off. If `PekkaBot.jar.new` is still listed, the swap didn't happen: the old version is running, so find out why before trying again.

6. Wait about 15 seconds, then check it:

   ```bash
   ssh -o BatchMode=yes pekkabot-vm 'systemctl is-active pekkabot; systemctl show pekkabot -p NRestarts -p ActiveEnterTimestamp; tail -n 40 ~/out.txt'
   ```

   It is healthy when the service is `active`, `NRestarts` isn't climbing on a second look, and `out.txt` shows it connected with no new exception.

7. Delete the temporary folder from step 3 on the PC, whether or not the deploy worked.

8. Tell the person the old and new commit, what changed in plain words, whether the bot is healthy, and the names of the backups. Don't delete older backups without asking.

## Going back

If the bot isn't healthy, put the old jar back:

```bash
ssh -o BatchMode=yes pekkabot-vm 'cd ~/PekkaBot && sudo -n systemctl stop pekkabot; cp -p PekkaBot.jar.bak-<stamp> PekkaBot.jar; sudo -n systemctl start pekkabot'
```

Check it again as in step 6, then tell the person what failed. Leave the database as it is unless the new version damaged it. Restoring the backup loses everything recorded since, so ask first.
