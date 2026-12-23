---
name: deploy-verify
description: Commit, push, deploy, and verify the change is live
disable-model-invocation: true
---
1. Run tests/build locally first
2. Stage the files of this change by name (never `git add -A`), then `git commit -m "$ARGUMENTS"`
3. git push (if hangs >30s, use gh api fallback)
4. Wait for deploy, then curl the affected URL and grep for the expected change
5. Report the verified diff, not just the commit SHA
