import apiClient, { unwrap } from './apiClient'
import type { CsvImportResponse, SuccessEnvelope } from '../types/api'

export async function importCsv(file: File): Promise<CsvImportResponse> {
  const formData = new FormData()
  formData.append('file', file)

  const response = await apiClient.post<SuccessEnvelope<CsvImportResponse>>(
    '/projects/import/csv',
    formData,
    {
      headers: {
        'Content-Type': 'multipart/form-data',
      },
    }
  )
  return unwrap(response)
}

export async function downloadCsvTemplate(): Promise<void> {
  const response = await fetch('/api/projects/import/csv-template')
  if (!response.ok) {
    throw new Error('Failed to download CSV template')
  }

  const blob = await response.blob()
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = 'project-performance-import-template.csv'
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
