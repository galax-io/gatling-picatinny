#!/usr/bin/env bash
#
# pre-commit_test.sh — tests for what pre-commit does with a file of a commit that is not formatted.
#
# Hermetic: a repository in a temp directory, and stubs of shfmt, ruff and sbt. Their rule is "no two spaces in a row":
# a file the stub formats loses them. A file that says BROKEN is one the sbt stub does not format, and a file that
# says SYNTAX is one the formatters cannot read. The hook runs as git runs it, through `git commit` with core.hooksPath.

set -uo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

pass=0
fail=0
check() {
  if [ "$2" = "$3" ]; then
    printf '  ✓ %s\n' "$1"
    pass=$((pass + 1))
  else
    printf '  ✗ %s\n     expected [%s], got [%s]\n' "$1" "$3" "$2"
    fail=$((fail + 1))
  fi
}

mkdir -p "$tmp/bin" "$tmp/repo/.githooks"
# shfmt -i 2 -ci [-w] <file>: prints the formatted file, or writes it
cat >"$tmp/bin/shfmt" <<'STUB'
#!/usr/bin/env bash
file="${!#}"
out="$(sed 's/  */ /g' "$file")"
case " $* " in *' -w '*) printf '%s\n' "$out" >"$file" ;; *) printf '%s\n' "$out" ;; esac
STUB
# ruff format [--check] [--quiet] <file>: a file that says SYNTAX cannot be read
cat >"$tmp/bin/ruff" <<'STUB'
#!/usr/bin/env bash
file="${!#}"
grep -q SYNTAX "$file" && exit 2
case " $* " in
  *' --check '*) ! grep -q '  ' "$file" ;;
  *) sed 's/  */ /g' "$file" >"$file.stub" && mv "$file.stub" "$file" ;;
esac
STUB
# sbt -batch scalafmtCheckAll scalafmtSbtCheck: fails while a Scala or sbt file of the build (not of a nested build) has
# two spaces in a row. sbt -batch "scalafmtOnly <file>...": formats the files, except one that says BROKEN. Any other
# command (the compile and the tests of pre-commit) succeeds. Each call is logged with its directory.
cat >"$tmp/bin/sbt" <<'STUB'
#!/usr/bin/env bash
# As sbt 2 without --server: its thin client reads several commands as one, and fails.
server=0
args=()
for a in "$@"; do
  case "$a" in
    --server) server=1 ;;
    *) args+=("$a") ;;
  esac
done
set -- ${args[@]+"${args[@]}"}
if [ "$server" = 0 ] && [ "$1" = -batch ] && [ "$#" -gt 2 ]; then exit 1; fi
echo "$PWD $*" >>"$SBT_LOG"
case "$*" in
  *scalafmtOnly*)
    for f in ${*#*scalafmtOnly }; do
      if ! grep -q BROKEN "$f"; then sed 's/  */ /g' "$f" >"$f.stub" && mv "$f.stub" "$f"; fi
    done
    ;;
  *scalafmtCheckAll*)
    while IFS= read -r f; do
      grep -q '  ' "$f" && exit 1
    done < <(find . -path ./.git -prune -o -type d -mindepth 1 -exec test -f '{}/build.sbt' ';' -prune -o \( -name '*.scala' -o -name '*.sbt' \) -print)
    ;;
esac
exit 0
STUB
chmod +x "$tmp/bin/"*

cp "$here/pre-commit" "$here/format-check" "$tmp/repo/.githooks/"
chmod +x "$tmp/repo/.githooks/"*
export PATH="$tmp/bin:$PATH" GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_SYSTEM=/dev/null SBT_LOG="$tmp/sbt.log"
cd "$tmp/repo" || exit 1
git init -q
git config user.email t@t
git config user.name t
mkdir -p src examples/nested/src
echo 'one two' >kept.py
echo 'name := "root"' >build.sbt
echo 'maxColumn = 128' >.scalafmt.conf
echo 'object Base' >src/Base.scala
echo 'name := "nested"' >examples/nested/build.sbt
cp .scalafmt.conf examples/nested/.scalafmt.conf
git add kept.py build.sbt .scalafmt.conf src/Base.scala examples/nested/build.sbt examples/nested/.scalafmt.conf
git commit -qm base
git config core.hooksPath .githooks
repo="$(pwd -P)"

commit() { # <git commit args...> -> exit code in $rc, output in $tmp/out
  rc=0
  git commit -qm c "$@" >"$tmp/out" 2>&1 || rc=$?
}
reset() {
  git reset -q --hard
  git clean -fdq -e .githooks
  : >"$SBT_LOG"
}
tracked_changes() { git status --short --untracked-files=no | tr -d '\n'; }

echo "pre-commit:"

printf 'a   b\n' >bad.py
printf 'c   d\n' >'bad one.sh'
git add bad.py 'bad one.sh'
commit
check "unformatted files: committed" "$rc" 0
check "unformatted Python: formatted in the commit" "$(git show HEAD:bad.py 2>/dev/null)" 'a b'
check "unformatted shell, a space in its name: formatted in the commit" "$(git show 'HEAD:bad one.sh' 2>/dev/null)" 'c d'
check "unformatted files: the working copy is the commit" "$(tracked_changes)" ""
check "unformatted files: said" "$(grep -c 'bad.py' "$tmp/out")" 1
reset

printf 'x y\n' >good.py
git add good.py
commit
check "formatted file: committed" "$rc" 0
check "formatted file: nothing said" "$(cat "$tmp/out")" ""
reset

printf 'p   q\n' >part.py
git add part.py
printf 'p   q\nnot staged\n' >part.py
commit
check "unformatted file staged in part: refused" "$rc" 1
check "unformatted file staged in part: named" "$(grep -c '  part.py' "$tmp/out")" 1
check "unformatted file staged in part: the index is untouched" "$(git show :part.py)" 'p   q'
check "unformatted file staged in part: the working copy is untouched" "$(cat part.py)" "$(printf 'p   q\nnot staged')"
reset

printf 'p q\n' >part-good.py
git add part-good.py
printf 'p q\nnot   staged\n' >part-good.py
commit
check "formatted file staged in part: committed as staged" "$rc:$(git show HEAD:part-good.py 2>/dev/null)" '0:p q'
reset

printf 'one   three\n' >kept.py
commit -a
check "commit -a: formatted in the commit" "$rc:$(git show HEAD:kept.py)" '0:one three'
check "commit -a: the index and the working copy are the commit" "$(tracked_changes)" ""
reset

# `git commit <path>` commits from an index of its own: what the hook adds there never reaches the repository's index.
printf 'one   four\n' >kept.py
git add kept.py
commit kept.py
check "commit <path> of an unformatted file: refused" "$rc" 1
check "commit <path> of an unformatted file: the working copy is untouched" "$(cat kept.py)" 'one   four'
reset

printf 'SYNTAX   x\n' >broken.py
git add broken.py
commit
check "file the formatter cannot read: refused" "$rc" 1
check "file the formatter cannot read: the index is untouched" "$(git show :broken.py)" 'SYNTAX   x'
reset

printf 'a   b\n' >only.py
git add only.py
rc=0
bash .githooks/format-check --all >/dev/null 2>&1 || rc=$?
check "format-check --all, as CI runs it: refuses" "$rc" 1
check "format-check --all, as CI runs it: changes nothing" "$(cat only.py)" 'a   b'
reset

# Scala: the staged files of a build are formatted with scalafmtOnly, and nothing else is
printf 'object   Main\n' >src/Main.scala
printf 'name := "root"\nval   v = 1\n' >build.sbt
git add src/Main.scala build.sbt
commit
check "Scala and sbt staged, unformatted: committed" "$rc" 0
check "unformatted Scala: formatted in the commit" "$(git show HEAD:src/Main.scala)" 'object Main'
check "unformatted sbt: formatted in the commit" "$(git show HEAD:build.sbt)" "$(printf 'name := "root"\nval v = 1')"
check "Scala and sbt: the working copy is the commit" "$(tracked_changes)" ""
check "Scala and sbt: the root build formats the staged files, once" \
  "$(grep -c "^$repo -batch scalafmtOnly $repo/build.sbt $repo/src/Main.scala\$" "$SBT_LOG")" 1
reset

printf 'object   Part\n' >src/Part.scala
git add src/Part.scala
printf 'object   Part\n// not staged\n' >src/Part.scala
commit
check "Scala staged in part: refused" "$rc" 1
check "Scala staged in part: named" "$(grep -c 'Part.scala' "$tmp/out")" 1
check "Scala staged in part: the index is untouched" "$(git show :src/Part.scala)" 'object   Part'
check "Scala staged in part: the working copy is untouched" "$(cat src/Part.scala)" "$(printf 'object   Part\n// not staged')"
check "Scala staged in part: sbt formats nothing" "$(grep -c scalafmtOnly "$SBT_LOG")" 0
reset

printf 'object   Path\n' >src/Path.scala
git add src/Path.scala
commit src/Path.scala
check "commit <path> of unformatted Scala: refused" "$rc" 1
check "commit <path> of unformatted Scala: the working copy is untouched" "$(cat src/Path.scala)" 'object   Path'
reset

printf 'object   Broken // BROKEN\n' >src/Broken.scala
git add src/Broken.scala
commit
check "Scala the sbt build cannot format: refused" "$rc" 1
check "Scala the sbt build cannot format: the build is listed" "$(grep -c '(scalafmt)' "$tmp/out")" 1
check "Scala the sbt build cannot format: the index is untouched" "$(git show :src/Broken.scala)" 'object   Broken // BROKEN'
reset

# a nested build with its own .scalafmt.conf and build.sbt formats its own files, and the root build does not
mkdir -p examples/nested/src
printf 'object   Nested\n' >examples/nested/src/Nested.scala
git add examples/nested/src/Nested.scala
commit
check "Scala of a nested build: committed" "$rc" 0
check "Scala of a nested build: formatted in the commit" "$(git show HEAD:examples/nested/src/Nested.scala)" 'object Nested'
check "Scala of a nested build: the nested build formats it" \
  "$(grep -c "^$repo/examples/nested -batch scalafmtOnly $repo/examples/nested/src/Nested.scala\$" "$SBT_LOG")" 1
check "Scala of a nested build: the root build formats nothing" "$(grep -c "^$repo -batch scalafmtOnly" "$SBT_LOG")" 0
reset

echo "pre-commit: $pass passed, $fail failed"
[ "$fail" = 0 ]
