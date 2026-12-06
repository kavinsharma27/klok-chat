#!/usr/bin/env bash
set -euo pipefail

REPO_URL="https://github.com/kavinsharma27/klok-chat.git"

git init -b main
git add .
git commit -m "Initial commit: KLOK CHAT API Android app, prompt, architecture, blueprint, web UI, agents & skills"
git remote remove origin 2>/dev/null || true
git remote add origin "$REPO_URL"
git push -u origin main

echo "Pushed successfully to $REPO_URL"
echo "To enable the live Web UI: GitHub Repo -> Settings -> Pages -> Branch: main -> Folder: /docs -> Save"
