# Interactions Project Filter

## Purpose

Scope the Interactions list API and UI to the project selected in the header, consistent with Dashboard behaviour.

## Requirements

### Requirement: Interactions API filters by project

The system SHALL support an optional `projectId` query parameter on `GET /api/interactions`. When `projectId` is provided, the response MUST include only interactions whose iteration belongs to an experiment under that project. When `projectId` is omitted, the response MUST include interactions from all projects.

#### Scenario: List interactions for a specific project

- **WHEN** a client requests `GET /api/interactions?projectId=<uuid>` with a valid project UUID
- **THEN** every returned interaction belongs to an experiment under that project

#### Scenario: List interactions without project filter

- **WHEN** a client requests `GET /api/interactions` without `projectId`
- **THEN** interactions from any project may be returned

#### Scenario: Project filter combined with model filter

- **WHEN** a client requests `GET /api/interactions?projectId=<uuid>&model=gpt-4o`
- **THEN** only interactions matching both the project and model are returned

### Requirement: Interactions page respects header project selection

The Interactions page SHALL use the header `ProjectSelector` value from `ProjectContext` to scope the interaction list. When a project is selected, the page MUST request interactions with that `projectId`. When **All Projects** is selected, the page MUST NOT send `projectId` and MUST show interactions from all projects.

#### Scenario: User selects a project in the header

- **WHEN** a user selects "Customer Support Bot" in the header Project selector and navigates to Interactions
- **THEN** the table shows only interactions for that project

#### Scenario: User selects All Projects

- **WHEN** a user selects "All Projects" in the header and views Interactions
- **THEN** the table shows interactions from all projects

#### Scenario: User changes project while on Interactions page

- **WHEN** a user changes the header project selection while viewing the Interactions list
- **THEN** the list refreshes to show interactions for the newly selected project and pagination resets to the first page

### Requirement: Project scoping aligns with dashboard behaviour

Interactions project filtering SHALL follow the same rules as the Dashboard: scoped when a project is selected, unscoped when **All Projects** is active.

#### Scenario: Consistent scoping with dashboard

- **WHEN** a user selects the same project in the header on Dashboard and Interactions
- **THEN** both pages show data limited to that project
