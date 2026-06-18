---
status: complete
phase: 05-cross-project-comparison-ux
source: 05-01-SUMMARY.md, 05-02-SUMMARY.md, 05-03-SUMMARY.md
started: 2026-06-18T02:00:00Z
updated: 2026-06-18T10:55:00Z
---

## Current Test

[testing complete]

## Tests

### 1. Open Comparison page
expected: Comparison page loads with project/experiment/iteration selectors and "Add to comparison" button
result: pass

### 2. External project badges in dropdown
expected: Opening the Project dropdown shows own projects with plain names and external/benchmark projects labeled with "(External)" and/or an orange External tag
result: pass

### 3. Add iteration to comparison basket
expected: Select a project, experiment, and one or more iterations, click "Add to comparison". Selected iterations appear as closable tags in the comparison basket below the button
result: pass

### 4. Cross-project basket persistence
expected: After adding an iteration from one project, switch to a different project and experiment, add another iteration. The basket retains iterations from both projects (tags show project · iteration labels)
result: pass

### 5. Comparison results with disambiguated labels
expected: With two or more iterations in the basket, a metrics table and charts ("Latency & Tokens Comparison", "Multi-Metric Radar") appear. Row/chart labels use "ProjectName · IterationName" format so same-named iterations from different projects are distinguishable
result: pass

### 6. Single-iteration warning
expected: With only one iteration in the basket, a warning alert appears asking to add at least one more iteration; charts/table do not render until basket has 2+
result: pass

## Summary

total: 6
passed: 6
issues: 0
pending: 0
skipped: 0
blocked: 0

## Gaps

[none yet]
