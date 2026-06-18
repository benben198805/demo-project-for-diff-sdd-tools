import apiClient from './apiClient';
import type { ImportResultResponse, SuccessEnvelope } from '../types/api';

export async function uploadCsv(file: File): Promise<ImportResultResponse> {
    const formData = new FormData();
    formData.append('file', file);

    const res = await apiClient.post<SuccessEnvelope<ImportResultResponse>>(
        '/import/csv',
        formData,
        { headers: { 'Content-Type': 'multipart/form-data' } }
    );
    return res.data.data;
}

export async function downloadSampleCsv(): Promise<Blob> {
    const res = await apiClient.get<Blob>('/import/sample.csv', { responseType: 'blob' });
    return res.data;
}

export function triggerSampleDownload(blob: Blob, filename = 'interaction-import-sample.csv'): void {
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = filename;
    anchor.click();
    URL.revokeObjectURL(url);
}
