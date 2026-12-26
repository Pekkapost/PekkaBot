#!/bin/bash
# Builds PekkaBot.jar from a commit, for the bot's Java 17 VM.
#
# Usage: build-jar.sh <commit> <output.jar>
#
# Builds from a clean export of the commit, so uncommitted changes never end up
# in the jar. Only config/BotConstants.java comes from the working copy. The jar
# and the temporary build both contain the bot token; the build is deleted on
# exit, the caller deletes the jar.
set -euo pipefail

[ $# -eq 2 ] || { echo "Usage: build-jar.sh <commit> <output.jar>" >&2; exit 1; }
root=$(cd "$(dirname "${BASH_SOURCE[0]}")/../../.." && pwd)
commit=$(git -C "$root" rev-parse --verify "$1^{commit}")
output=$(cd "$(dirname "$2")" && pwd)/$(basename "$2")
constants=$root/config/BotConstants.java
[ -f "$constants" ] || { echo "config/BotConstants.java is missing here, so there is no token to build with." >&2; exit 1; }

jdk=
for candidate in "/c/Program Files/Java"/jdk-17*/bin "${JAVA_HOME:-}/bin" "$(dirname "$(command -v javac || echo /none/javac)")"; do
    if [ -x "$candidate/jar" ] && "$candidate/javac" --release 17 -version >/dev/null 2>&1; then
        jdk=$candidate
        break
    fi
done
[ -n "$jdk" ] || { echo "No JDK 17 or newer was found." >&2; exit 1; }

umask 077
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/source" "$work/classes"
git -C "$root" archive "$commit" | tar -x -C "$work/source"
cp "$constants" "$work/source/config/"

cd "$work/source"
find src -name '*.java' -print0 | xargs -0 "$jdk/javac" --release 17 -encoding UTF-8 -nowarn \
    -d "$work/classes" -cp 'libs/*' Connection.java config/BotConstants.java

cd "$work/classes"
for library in ../source/libs/*.jar; do
    "$jdk/jar" xf "$library"
done
# The libraries' own manifest and signatures don't apply to the combined jar.
rm -f META-INF/MANIFEST.MF META-INF/*.SF META-INF/*.RSA META-INF/*.DSA

# Record the commit, so the next deploy can tell what the VM is running.
{
    tr -d '\r' < ../source/META-INF/MANIFEST.MF | sed '/^$/d'
    echo "Git-Commit: $commit"
} > ../manifest.txt
"$jdk/jar" cfm ../PekkaBot.jar ../manifest.txt .
mv ../PekkaBot.jar "$output"
echo "Built $(git -C "$root" log -1 --format='%h %s' "$commit")"
