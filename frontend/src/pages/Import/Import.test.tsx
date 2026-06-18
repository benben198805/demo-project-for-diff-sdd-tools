import { render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, it, expect, vi, beforeEach } from 'vitest'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter } from 'react-router-dom'
import Import from './Import'
import type { CsvImportResponse } from '../../types/api'

const mockNavigate = vi.fn()

vi.mock('react-router-dom', async () => {
  const actual = await vi.importActual<typeof import('react-router-dom')>('react-router-dom')
  return {
    ...actual,
    useNavigate: () => mockNavigate,
  }
})

const mockImportCsv = vi.fn()
const mockDownloadTemplate = vi.fn()

vi.mock('../../services/importService', () => ({
  importCsv: (...args: unknown[]) => mockImportCsv(...args),
  downloadCsvTemplate: () => mockDownloadTemplate(),
}))

const successResponse: CsvImportResponse = {
  totalRows: 2,
  successCount: 2,
  failureCount: 0,
  message: null,
  errors: [],
  projects: [
    { projectName: 'my-project', created: true, rowsImported: 2, rowsFailed: 0 },
  ],
}

function renderImport() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <Import />
      </MemoryRouter>
    </QueryClientProvider>
  )
}

describe('Import', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    mockDownloadTemplate.mockResolvedValue(undefined)
  })

  it('renders upload form and help text', () => {
    renderImport()
    expect(screen.getByRole('heading', { name: /import/i })).toBeTruthy()
    expect(screen.getAllByText(/project_name/i).length).toBeGreaterThan(0)
    expect(screen.getByText(/Comparison/i)).toBeTruthy()
    expect(screen.getByRole('button', { name: /download csv template/i })).toBeTruthy()
    expect(screen.getByRole('button', { name: /^import$/i })).toBeTruthy()
  })

  it('shows success counts after import', async () => {
    mockImportCsv.mockResolvedValue(successResponse)
    const user = userEvent.setup()
    renderImport()

    const file = new File(['project_name,experiment_name\n'], 'import.csv', { type: 'text/csv' })
    const input = document.querySelector('input[type="file"]') as HTMLInputElement
    await user.upload(input, file)

    await user.click(screen.getByRole('button', { name: /^import$/i }))

    expect(await screen.findByText('Import Results')).toBeTruthy()
    expect(screen.getAllByText('my-project').length).toBeGreaterThan(0)
    expect(screen.getByText('Created')).toBeTruthy()
    expect(mockImportCsv).toHaveBeenCalled()
  })

  it('shows error message when import fails', async () => {
    mockImportCsv.mockRejectedValue(new Error('File must be a CSV (.csv)'))
    const user = userEvent.setup()
    renderImport()

    const file = new File(['bad'], 'import.csv', { type: 'text/csv' })
    const input = document.querySelector('input[type="file"]') as HTMLInputElement
    await user.upload(input, file)

    await user.click(screen.getByRole('button', { name: /^import$/i }))

    await waitFor(() => {
      expect(screen.getByText('Import failed')).toBeTruthy()
      expect(screen.getByText('File must be a CSV (.csv)')).toBeTruthy()
    })
  })
})
