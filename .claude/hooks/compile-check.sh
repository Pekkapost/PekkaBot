#!/bin/bash
# PostToolUse hook. After a Java file is edited, compiles the whole bot into a
# temporary folder and hands any errors back to Claude. It uses a placeholder
# BotConstants, so the real token is never read.

file=$(grep -oE '"file_path": *"([^"\\]|\\.)*"' | head -n 1 | sed -E 's/^"file_path": *"(.*)"$/\1/')
file=${file//\\\\//}
[[ $file == *.java && -f $file ]] || exit 0

# Start from the edited file, so this also works in a git worktree.
root=$(dirname "$file")
while [ ! -f "$root/Connection.java" ]; do
    parent=$(dirname "$root")
    [ "$parent" != "$root" ] || exit 0
    root=$parent
done
cd "$root" || exit 0

javac=
for candidate in "$JAVA_HOME/bin/javac" "$(command -v javac)" "/c/Program Files/Java"/jdk-*/bin/javac; do
    # 17 is what the bot runs on; older compilers don't know --release 17.
    if [ -x "$candidate" ] && "$candidate" --release 17 -version >/dev/null 2>&1; then
        javac=$candidate
        break
    fi
done
if [ -z "$javac" ]; then
    echo '{"systemMessage": "No JDK 17 or newer was found, so the compile check was skipped."}'
    exit 0
fi

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/config" "$work/out"
cat > "$work/config/BotConstants.java" <<'JAVA'
package config;

public class BotConstants {
    public static final String   discordToken   = "placeholder";
    public static final String   discordOwner   = "0";
    public static final String[] discordCoOwner = {};
    public static final String   prefix         = "p!";
}
JAVA

if ! problems=$(find src -name '*.java' -print0 | xargs -0 "$javac" --release 17 -encoding UTF-8 -nowarn \
        -d "$work/out" -cp 'libs/*' Connection.java "$work/config/BotConstants.java" 2>&1); then
    echo "The bot doesn't compile. If this is partway through a larger change, finish it first." >&2
    grep -v '^Picked up ' <<<"$problems" | head -n 40 >&2
    exit 2
fi
