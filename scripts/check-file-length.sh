#!/usr/bin/env bash
set -euo pipefail
# 下面的路径都相对仓库根目录；在子目录里跑时 git ls-files 会返回空，检查就形同虚设。
cd "$(git rev-parse --show-toplevel)"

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
