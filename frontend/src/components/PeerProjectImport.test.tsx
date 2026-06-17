import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { describe, it, expect, vi, beforeEach } from 'vitest';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import PeerProjectImport from './PeerProjectImport';

vi.mock('../services/peerProjectService', () => ({
    importPeerProject: vi.fn(),
    downloadImportTemplate: vi.fn(),
}));

vi.mock('../context/ProjectContext', () => ({
    useProjectContext: () => ({ selectedProjectId: 'home-project-id', setSelectedProjectId: vi.fn() }),
}));

import { importPeerProject, downloadImportTemplate } from '../services/peerProjectService';

function renderComponent() {
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    return render(
        <QueryClientProvider client={qc}>
            <PeerProjectImport />
        </QueryClientProvider>
    );
}

describe('PeerProjectImport', () => {
    beforeEach(() => {
        vi.mocked(importPeerProject).mockReset();
        vi.mocked(downloadImportTemplate).mockReset();
    });

    it('renders import and template buttons', () => {
        renderComponent();
        expect(screen.getByRole('button', { name: /import peer project/i })).toBeTruthy();
        expect(screen.getByRole('button', { name: /download import template/i })).toBeTruthy();
    });

    it('calls import API when file selected', async () => {
        vi.mocked(importPeerProject).mockResolvedValue({
            rowsTotal: 1,
            rowsImported: 1,
            rowsFailed: 0,
            homeProjectRowsImported: 0,
            errors: [],
            projectsAffected: ['Peer'],
            interactionCount: 1,
        });

        renderComponent();
        const file = new File(['csv'], 'test.csv', { type: 'text/csv' });
        const input = document.querySelector('input[type="file"]') as HTMLInputElement;
        fireEvent.change(input, { target: { files: [file] } });

        await waitFor(() => {
            expect(importPeerProject).toHaveBeenCalledWith(file, 'home-project-id');
        });
    });

    it('downloads template on button click', async () => {
        vi.mocked(downloadImportTemplate).mockResolvedValue();
        renderComponent();
        fireEvent.click(screen.getByRole('button', { name: /download import template/i }));
        await waitFor(() => expect(downloadImportTemplate).toHaveBeenCalled());
    });

    it('shows errors when import has failures', async () => {
        vi.mocked(importPeerProject).mockResolvedValue({
            rowsTotal: 2,
            rowsImported: 1,
            rowsFailed: 1,
            homeProjectRowsImported: 0,
            errors: [{ row: 3, message: 'bad date' }],
            projectsAffected: ['Peer'],
            interactionCount: 1,
        });

        renderComponent();
        const file = new File(['csv'], 'test.csv', { type: 'text/csv' });
        const input = document.querySelector('input[type="file"]') as HTMLInputElement;
        fireEvent.change(input, { target: { files: [file] } });

        await waitFor(() => {
            expect(screen.getByText(/1 row\(s\) failed/i)).toBeTruthy();
            expect(screen.getByText(/bad date/i)).toBeTruthy();
        });
    });
});
