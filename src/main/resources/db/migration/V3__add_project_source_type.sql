-- V3: Add source_type discriminator and composite unique index on (normalised_name, source_type)

ALTER TABLE projects ADD COLUMN source_type VARCHAR(20) NOT NULL DEFAULT 'OWN';
ALTER TABLE projects ADD CONSTRAINT chk_projects_source_type CHECK (source_type IN ('OWN', 'EXTERNAL'));
UPDATE projects SET source_type = 'OWN';
DROP INDEX IF EXISTS idx_projects_normalised_name;
CREATE UNIQUE INDEX idx_projects_normalised_name_source_type ON projects (normalised_name, source_type);
