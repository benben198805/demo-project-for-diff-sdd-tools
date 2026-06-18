import apiClient from './apiClient';
import type {
    SuccessEnvelope,
    IterationMetrics,
    ProjectResponse,
    ExperimentResponse,
    IterationResponse,
    PagedResponse,
} from '../types/api';

export interface IterationOption {
    value: string;
    label: string;
    projectId: string;
    projectName: string;
    experimentName: string;
    iterationName: string;
}

export async function fetchComparison(iterationIds: string[]): Promise<IterationMetrics[]> {
    const params = new URLSearchParams();
    iterationIds.forEach((id) => params.append('iterationIds', id));
    const res = await apiClient.get<SuccessEnvelope<IterationMetrics[]>>(
        `/comparison?${params.toString()}`
    );
    return res.data.data;
}

export async function fetchAllIterationOptions(): Promise<IterationOption[]> {
    const projectsRes = await apiClient.get<SuccessEnvelope<PagedResponse<ProjectResponse>>>(
        '/projects?size=100'
    );
    const projects = projectsRes.data.data.content;
    const options: IterationOption[] = [];

    for (const project of projects) {
        const expRes = await apiClient.get<SuccessEnvelope<ExperimentResponse[]>>(
            `/projects/${project.id}/experiments`
        );
        for (const experiment of expRes.data.data) {
            const iterRes = await apiClient.get<SuccessEnvelope<IterationResponse[]>>(
                `/experiments/${experiment.id}/iterations`
            );
            for (const iteration of iterRes.data.data) {
                options.push({
                    value: iteration.id,
                    label: `${project.name} / ${experiment.name} / ${iteration.name}`,
                    projectId: project.id,
                    projectName: project.name,
                    experimentName: experiment.name,
                    iterationName: iteration.name,
                });
            }
        }
    }

    return options;
}
