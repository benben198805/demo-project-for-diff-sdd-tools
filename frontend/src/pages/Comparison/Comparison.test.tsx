import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, it, expect, vi } from 'vitest';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import Comparison from './Comparison';

vi.mock('../../services/comparisonService', () => ({
    fetchComparison: vi.fn().mockResolvedValue([
        {
            iterationId: 'aaaa-bbbb-cccc-dddd-eeee',
            iterationName: 'Iteration A',
            avgLatencyMs: 200,
            avgTokensIn: 100,
            avgTokensOut: 50,
            avgTotalTokens: 150,
            toolCallRate: 2.0,
            avgEstimatedCost: '0.01',
            interactionCount: 5,
        },
        {
            iterationId: 'ffff-0000-1111-2222-3333',
            iterationName: 'Iteration B',
            avgLatencyMs: 400,
            avgTokensIn: 200,
            avgTokensOut: 100,
            avgTotalTokens: 300,
            toolCallRate: 3.5,
            avgEstimatedCost: '0.02',
            interactionCount: 8,
        },
    ]),
    fetchIterationCatalog: vi.fn().mockResolvedValue([
        {
            iterationId: 'aaaa-bbbb-cccc-dddd-eeee',
            projectName: 'My Project',
            experimentName: 'Support Bot Eval',
            iterationName: 'gpt-4o-baseline',
            label: 'My Project / Support Bot Eval / gpt-4o-baseline',
        },
        {
            iterationId: 'ffff-0000-1111-2222-3333',
            projectName: 'Reference Benchmark',
            experimentName: 'Support Bot Eval',
            iterationName: 'claude-sonnet-v2',
            label: 'Reference Benchmark / Support Bot Eval / claude-sonnet-v2',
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
    it('renders heading', () => {
        renderComparison();
        expect(screen.getByRole('heading', { name: /iteration comparison/i })).toBeTruthy();
    });

    it('renders flat iteration multi-select with composite labels', async () => {
        renderComparison();
        expect(screen.getAllByLabelText(/select iterations/i).length).toBeGreaterThan(0);
        await userEvent.click(screen.getByRole('combobox'));
        expect(await screen.findByText('My Project / Support Bot Eval / gpt-4o-baseline')).toBeTruthy();
        expect(screen.getByText('Reference Benchmark / Support Bot Eval / claude-sonnet-v2')).toBeTruthy();
    });
});
