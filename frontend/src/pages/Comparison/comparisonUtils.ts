import type { ProjectResponse } from '../../types/api';

export type ComparisonBasketItem = {
    iterationId: string;
    iterationName: string;
    projectName: string;
    sourceType?: 'OWN' | 'EXTERNAL';
};

export function isExternalProject(project: ProjectResponse): boolean {
    return project.sourceType === 'EXTERNAL';
}

export function formatProjectOptionLabel(project: ProjectResponse): string {
    if (isExternalProject(project)) {
        return `${project.name} (External)`;
    }
    return project.name;
}

export function formatComparisonLabel(item: ComparisonBasketItem): string {
    return `${item.projectName} · ${item.iterationName}`;
}
