#!/bin/bash
# PreToolUse hook for shell commands. Blocks the obvious ways to print, upload
# or commit the bot token file, and to print the live data folder.
#
# This catches accidents, not every possible command. The deny rules in
# settings.json cover Claude's own file tools.

input=$(cat)

# The raw JSON value of tool_input.command, so descriptions and paths elsewhere
# in the input can't trigger a match.
command=$(grep -oE '"command": *"([^"\\]|\\.)*"' <<<"$input" | head -n 1)
[ -n "$command" ] || exit 0

# Turn the escaped backslashes of Windows paths into slashes first, so the \n in
# a path like C:\new isn't taken for a line break, which separates commands.
command=${command//\\\\//}
command=${command//\\n/;}

start='(^|[^[:alnum:]_.-])'
gap='[^|;&]*'
print='(cat|bat|head|tail|less|more|nl|grep|egrep|rg|sed|awk|strings|xxd|od|base64|type|gc|get-content|select-string|sls)'
send='(scp|rsync|curl|wget|git +(-C +[^ ]+ +)?(add|stage))'
token='(BotConstants\.(py|java|class)|config/\*)'

if grep -qiE "$start($print|$send) $gap$token" <<<"$command"; then
    echo "Blocked: BotConstants holds the bot token, so it can't be printed, uploaded or committed. The README lists the fields it needs." >&2
    exit 2
fi
if grep -qiE "$start$print ($gap[^[:alnum:]_])?data/" <<<"$command"; then
    echo "Blocked: data/ holds live member data, so it can't be printed. Work from the code that reads it, or ask the person." >&2
    exit 2
fi
exit 0
