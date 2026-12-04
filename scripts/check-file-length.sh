#!/usr/bin/env bash
set -euo pipefail

limit=400
allowlist="scripts/file-length-allowlist.txt"
status=0

while IFS= read -r file; do
  lines=$(wc -l < "$file" | tr -d ' ')
  (( lines <= limit )) && continue
  allowed=$(awk -v f="$file" '$2 == f { print $1 }' "$allowlist")
  if [[ -z "$allowed" ]]; then
    echo "::error file=$file::$lines lines (limit $limit). Split it, moving code without changing logic."
    status=1
  elif (( lines > allowed )); then
    echo "::error file=$file::$lines lines, allowlist caps it at $allowed. It may only shrink."
    status=1
  fi
done < <(git ls-files 'ios/*.swift')

exit $status
