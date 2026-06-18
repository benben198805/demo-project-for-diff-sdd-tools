import { render, screen } from '@testing-library/react';
import { describe, it, expect, vi } from 'vitest';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import Comparison from './Comparison';

vi.mock('../../services/comparisonService', () => ({
    fetchAllIterationOptions: vi.fn().mockResolvedValue([
        {
            value: 'iter-a',
            label: 'Project A / Exp 1 / Run A',
            projectId: 'proj-a',
            projectName: 'Project A',
            experimentName: 'Exp 1',
            iterationName: 'Run A',
        },
        {
            value: 'iter-b',
            label: 'Project B / Exp 2 / Run B',
            projectId: 'proj-b',
            projectName: 'Project B',
            experimentName: 'Exp 2',
            iterationName: 'Run B',
        },
    ]),
    fetchComparison: vi.fn().mockResolvedValue([
        {
            iterationId: 'iter-a',
            iterationName: 'Run A',
            avgLatencyMs: 200,
            avgTokensIn: 100,
            avgTokensOut: 50,
            avgTotalTokens: 150,
            toolCallRate: 2.0,
            avgEstimatedCost: '0.01',
            interactionCount: 5,
        },
        {
            iterationId: 'iter-b',
            iterationName: 'Run B',
            avgLatencyMs: 400,
            avgTokensIn: 200,
            avgTokensOut: 100,
            avgTotalTokens: 300,
            toolCallRate: 3.5,
            avgEstimatedCost: '0.02',
            interactionCount: 8,
        },
    ]),
}));

function renderComparison() {
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    return render(
        <QueryClientProvider client={qc}>
            <Comparison />
        </QueryClientProvider>
    );
}

describe('Comparison', () => {
    it('renders heading and cross-project help text', () => {
        renderComparison();
        expect(screen.getByRole('heading', { name: /iteration comparison/i })).toBeTruthy();
        expect(screen.getByText(/cross-project/i)).toBeTruthy();
    });

    it('renders iteration selection controls', async () => {
        renderComparison();
        expect(await screen.findByText(/select iterations to compare/i)).toBeTruthy();
        expect(screen.getByText(/filter by project/i)).toBeTruthy();
    });
});
