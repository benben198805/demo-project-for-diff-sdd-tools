# Cross-Project Comparison

## Purpose

Compare iteration metrics between the user's home project and imported peer projects.

## Requirements

### Requirement: Cross-project comparison endpoint

The system SHALL expose `GET /api/cross-project-comparison` accepting query parameters `homeIterationIds` (list of UUIDs) and `peerIterationIds` (list of UUIDs). The combined count of IDs MUST be at least 2. Each ID MUST reference an existing iteration. The response SHALL return aggregated iteration metrics (average latency, tokens, tool call rate, estimated cost, interaction count) with each iteration annotated by `role: home` or `role: peer`.

#### Scenario: Compare home and peer iterations

- **WHEN** a client requests `GET /api/cross-project-comparison?homeIterationIds=<id1>&peerIterationIds=<id2>` with two valid iteration IDs
- **THEN** the system returns HTTP 200 with two metric objects, one with `role: home` and one with `role: peer`

#### Scenario: Multiple iterations per side

- **WHEN** a client provides 2 home iteration IDs and 2 peer iteration IDs
- **THEN** the system returns HTTP 200 with 4 metric objects, each with the correct `role` annotation

#### Scenario: Fewer than two total iterations

- **WHEN** a client provides only one iteration ID across both parameters
- **THEN** the system returns HTTP 400 with a message that at least two iterations are required

#### Scenario: Unknown iteration ID

- **WHEN** any provided iteration ID does not exist
- **THEN** the system returns HTTP 404 identifying the missing iteration

### Requirement: Cross-project comparison UI

The Comparison page SHALL allow the user to select iterations from the home project (via existing project/experiment hierarchy) and iterations from a peer project (including those created by CSV import). When both home and peer iterations are selected (combined count ≥ 2), the page SHALL fetch metrics from `GET /api/cross-project-comparison` and render the comparison table and charts with visual distinction between home and peer series.

#### Scenario: User compares home project against imported peer

- **WHEN** a user has imported a peer project via CSV and selects 1+ home iterations and 1+ peer iterations
- **THEN** the comparison table and charts display metrics for all selected iterations with home vs peer labels

#### Scenario: Insufficient selections

- **WHEN** the user has selected only iterations from one side (home only or peer only) with fewer than 2 total
- **THEN** the page displays a warning that at least two iterations from home and/or peer are needed for cross-project comparison

#### Scenario: Fallback to same-scope comparison

- **WHEN** the user selects 2+ iterations from the same experiment without using peer import flow
- **THEN** the page MAY use existing `GET /api/comparison` behaviour for backward compatibility

### Requirement: Home vs peer terminology in UI

The Comparison page SHALL label the user's primary project context as "Home project" and imported or externally sourced comparison targets as "Peer project" in selectors and chart legends.

#### Scenario: Labels visible during comparison

- **WHEN** cross-project comparison results are displayed
- **THEN** chart legends and table rows indicate whether each iteration belongs to the home or peer project
