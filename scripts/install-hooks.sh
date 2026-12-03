#!/usr/bin/env bash
# install-hooks.sh — point this clone's git hooks at .githooks/, so every commit, an agent's included,
# is formatted as it is made. Run once per clone or worktree.

set -euo pipefail

root="$(git rev-parse --show-toplevel)"
git -C "$root" config core.hooksPath .githooks
chmod +x "$root/.githooks/"*
echo "hooks: core.hooksPath=.githooks"
echo "pre-commit formats with lefthook (lefthook.yml): brew install lefthook sbt ktlint shfmt ruff"
