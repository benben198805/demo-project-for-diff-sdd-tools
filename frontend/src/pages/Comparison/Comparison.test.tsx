import { render, screen } from '@testing-library/react';
import { describe, it, expect, vi } from 'vitest';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import Comparison from './Comparison';

vi.mock('../../services/apiClient', () => ({
    default: {
        get: vi.fn().mockResolvedValue({ data: { data: [] } }),
    },
}));

vi.mock('../../context/ProjectContext', () => ({
    useProjectContext: () => ({ selectedProjectId: 'home-id', setSelectedProjectId: vi.fn() }),
}));

vi.mock('../../services/comparisonService', () => ({
    fetchComparison: vi.fn().mockResolvedValue([]),
    fetchCrossProjectComparison: vi.fn().mockResolvedValue([
        {
            iterationId: 'aaaa-bbbb-cccc-dddd-eeee',
            iterationName: 'Home Iter',
            avgLatencyMs: 200,
            avgTokensIn: 100,
            avgTokensOut: 50,
            avgTotalTokens: 150,
            toolCallRate: 2.0,
            avgEstimatedCost: '0.01',
            interactionCount: 5,
            role: 'home',
        },
        {
            iterationId: 'ffff-0000-1111-2222-3333',
            iterationName: 'Peer Iter',
            avgLatencyMs: 400,
            avgTokensIn: 200,
            avgTokensOut: 100,
            avgTotalTokens: 300,
            toolCallRate: 3.5,
            avgEstimatedCost: '0.02',
            interactionCount: 8,
            role: 'peer',
        },
    ]),
}));

vi.mock('../../components/PeerProjectImport', () => ({
    default: () => <div data-testid="peer-import">Peer Import</div>,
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
    it('renders cross-project heading', () => {
        renderComparison();
        expect(screen.getByRole('heading', { name: /cross-project comparison/i })).toBeTruthy();
    });

    it('renders peer import component', () => {
        renderComparison();
        expect(screen.getByTestId('peer-import')).toBeTruthy();
    });

    it('renders home and peer selectors', () => {
        renderComparison();
        expect(screen.getAllByLabelText(/select home experiment/i).length).toBeGreaterThan(0);
        expect(screen.getAllByLabelText(/select peer project/i).length).toBeGreaterThan(0);
        expect(screen.getAllByLabelText(/select peer iterations/i).length).toBeGreaterThan(0);
    });
});
