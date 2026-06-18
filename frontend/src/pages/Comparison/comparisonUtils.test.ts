import { describe, it, expect } from 'vitest';
import {
    formatComparisonLabel,
    formatProjectOptionLabel,
    isExternalProject,
    type ComparisonBasketItem,
} from './comparisonUtils';
import type { ProjectResponse } from '../../types/api';

const baseProject = (overrides: Partial<ProjectResponse>): ProjectResponse => ({
    id: 'proj-1',
    name: 'Test Project',
    description: null,
    createdAt: '2026-06-18T00:00:00Z',
    ...overrides,
});

describe('comparisonUtils', () => {
    it('formatProjectOptionLabel appends External for EXTERNAL sourceType', () => {
        const project = baseProject({ name: 'Benchmark', sourceType: 'EXTERNAL' });
        expect(formatProjectOptionLabel(project)).toBe('Benchmark (External)');
    });

    it('formatProjectOptionLabel returns plain name for OWN or undefined sourceType', () => {
        expect(formatProjectOptionLabel(baseProject({ sourceType: 'OWN' }))).toBe('Test Project');
        expect(formatProjectOptionLabel(baseProject({}))).toBe('Test Project');
    });

    it('isExternalProject returns true only for EXTERNAL', () => {
        expect(isExternalProject(baseProject({ sourceType: 'EXTERNAL' }))).toBe(true);
        expect(isExternalProject(baseProject({ sourceType: 'OWN' }))).toBe(false);
    });

    it('formatComparisonLabel disambiguates same iteration name across projects', () => {
        const own: ComparisonBasketItem = {
            iterationId: '1',
            iterationName: 'v1',
            projectName: 'My Agent',
            sourceType: 'OWN',
        };
        const external: ComparisonBasketItem = {
            iterationId: '2',
            iterationName: 'v1',
            projectName: 'Benchmark Agent',
            sourceType: 'EXTERNAL',
        };
        expect(formatComparisonLabel(own)).toBe('My Agent · v1');
        expect(formatComparisonLabel(external)).toBe('Benchmark Agent · v1');
        expect(formatComparisonLabel(own)).not.toBe(formatComparisonLabel(external));
    });
});
