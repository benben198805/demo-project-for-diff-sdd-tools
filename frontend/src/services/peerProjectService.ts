import apiClient from './apiClient';
import type { PeerProjectImportResponse, SuccessEnvelope } from '../types/api';

export async function importPeerProject(
    file: File,
    homeProjectId?: string | null
): Promise<PeerProjectImportResponse> {
    const formData = new FormData();
    formData.append('file', file);
    if (homeProjectId) {
        formData.append('homeProjectId', homeProjectId);
    }
    const res = await apiClient.post<SuccessEnvelope<PeerProjectImportResponse>>(
        '/peer-projects/import',
        formData,
        { headers: { 'Content-Type': 'multipart/form-data' } }
    );
    return res.data.data;
}

export async function downloadImportTemplate(): Promise<void> {
    const res = await apiClient.get('/peer-projects/import-template', {
        responseType: 'blob',
    });
    const url = window.URL.createObjectURL(new Blob([res.data]));
    const link = document.createElement('a');
    link.href = url;
    link.setAttribute('download', 'peer-project-import-template.csv');
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
}
