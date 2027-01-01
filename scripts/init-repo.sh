#!/usr/bin/env bash
set -euo pipefail

REPO_NAME="${1:-b2b-billing-platform}"
VISIBILITY="${2:-private}"

if [ ! -d .git ]; then
  git init -b main
fi

if [ ! -f .env ] && [ -f .env.example ]; then
  cp .env.example .env
fi

git add .
if ! git diff --cached --quiet; then
  git commit -m "chore: bootstrap repo layout and local infra"
fi

if command -v gh >/dev/null 2>&1; then
  echo "Creating GitHub repo '${REPO_NAME}' (${VISIBILITY})..."
  gh repo create "${REPO_NAME}" "--${VISIBILITY}" --source=. --remote=origin --push
else
  echo "gh CLI not found. Local git repo is ready."
  echo "Create an empty repo on GitHub named '${REPO_NAME}', then run:"
  echo "  git remote add origin https://github.com/<your-username>/${REPO_NAME}.git"
  echo "  git push -u origin main"
fi
