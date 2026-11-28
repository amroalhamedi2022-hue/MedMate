# MedMate — Big Boss handoff

Snapshot 2026-11-28. Documentation only; README/open PR metadata reviewed, not full code audit or fresh CI/device certification.

## Product and constraints
Android-only offline personal medical study app. Sanitized source import; medical documents, models, personal data and signing keys excluded from GitHub.

## Observed development checkpoint
Default branch automation/medmate-safe-source-import-20261023; PR #1 06eb0c40d3a8682729e0964b9ffc7867eb5769eb imports sanitized v0.9.1 Android source and tests.

## Authoritative plans and evidence
README.md; PR #1; original MedMate engineering plan in private archive.

## Execution sequence and acceptance
1. Reconcile staged import; audit source and dependency licenses and ensure no private documents or network leakage. 2. Validate offline document import, search, study workflows, source-linked medical information and RTL/EN. 3. Test large files, data handling, and device performance; use only approved content. 4. Signed stable release after acceptance; avoid clinical decision claims without review.

## Build and test
Read Gradle/CI on PR #1, run source/Android tests and device smoke. No exact build command asserted without branch inspection.

## Resume procedure
Read AGENTS.md if present, original plans, current default branch, open PR heads/base/ancestry, exact SHA Actions and artifacts; compare against this snapshot. Choose newest compatible cumulative implementation, never overwrite newer changes. Record completed / remaining / blocked with exact commit and test evidence. Work in substantial nonduplicate batches; build at meaningful milestones, not each change. Before publishing, check package/version/signing continuity, licenses, offline/privacy policy and real-device acceptance where applicable. Do not infer completion from PR title or CI alone.

## Private handoff boundary
Owner-only material (keys, passwords, private data, ROMs, personal documents, original restricted assets) stays outside GitHub in access-restricted owner storage. Consult the private Big Boss Drive register. No secret values or private links are included here. If missing, record blocker; do not generate replacement keys for installed apps.

## Cross-project law
A lot of work to reach our goal as perfect as possible and as masterpiece as possible at best time. Master functionality in a masterpiece app. Evidence over claims; optimize time/cost; no duplicated work.
