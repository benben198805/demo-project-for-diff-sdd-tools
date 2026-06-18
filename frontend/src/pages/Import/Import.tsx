import React, { useState } from 'react'
import {
  Alert,
  Button,
  Card,
  Collapse,
  Space,
  Table,
  Tag,
  Typography,
  Upload,
  message,
} from 'antd'
import type { UploadFile, RcFile } from 'antd/es/upload/interface'
import { DownloadOutlined, InboxOutlined, SwapOutlined } from '@ant-design/icons'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router-dom'
import { downloadCsvTemplate, importCsv } from '../../services/importService'
import type { CsvImportError, CsvImportProjectSummary, CsvImportResponse } from '../../types/api'

const { Title, Paragraph, Text } = Typography
const { Dragger } = Upload

const projectColumns = [
  {
    title: 'Project',
    dataIndex: 'projectName',
    key: 'projectName',
  },
  {
    title: 'Action',
    key: 'created',
    render: (_: unknown, record: CsvImportProjectSummary) =>
      record.created ? <Tag color="green">Created</Tag> : <Tag color="blue">Merged</Tag>,
  },
  {
    title: 'Imported',
    dataIndex: 'rowsImported',
    key: 'rowsImported',
  },
  {
    title: 'Failed',
    dataIndex: 'rowsFailed',
    key: 'rowsFailed',
  },
]

const errorColumns = [
  { title: 'Row', dataIndex: 'rowNumber', key: 'rowNumber', width: 80 },
  { title: 'Field', dataIndex: 'field', key: 'field', width: 120, render: (v: string | null) => v ?? '—' },
  { title: 'Message', dataIndex: 'message', key: 'message' },
]

const Import: React.FC = () => {
  const [fileList, setFileList] = useState<UploadFile[]>([])
  const [result, setResult] = useState<CsvImportResponse | null>(null)
  const [errorMessage, setErrorMessage] = useState<string | null>(null)
  const queryClient = useQueryClient()
  const navigate = useNavigate()

  const importMutation = useMutation({
    mutationFn: importCsv,
    onSuccess: (data) => {
      setResult(data)
      setErrorMessage(null)
      queryClient.invalidateQueries({ queryKey: ['interactions'] })
      queryClient.invalidateQueries({ queryKey: ['dashboard'] })
      queryClient.invalidateQueries({ queryKey: ['projects'] })
    },
    onError: (err: Error) => {
      setResult(null)
      setErrorMessage(err.message)
    },
  })

  const downloadMutation = useMutation({
    mutationFn: downloadCsvTemplate,
    onError: () => {
      message.error('Failed to download CSV template')
    },
  })

  const selectedFile = fileList[0]?.originFileObj as File | undefined

  const handleImport = () => {
    if (selectedFile) {
      importMutation.mutate(selectedFile)
    }
  }

  return (
    <div>
      <Title level={3} style={{ marginBottom: 8 }} aria-label="Import">
        Import CSV
      </Title>
      <Paragraph type="secondary" style={{ maxWidth: 720 }}>
        Upload a CSV file to import LLM performance data. Each row&apos;s{' '}
        <Text code>project_name</Text> controls create vs merge — new names create a project;
        existing names merge into that project. No project selection is required here.
        After import, use the{' '}
        <Text strong>Comparison</Text> view to compare your imported project against sample
        platform data (e.g. load sample data first, then import rows targeting different project names).
      </Paragraph>

      <Card style={{ marginBottom: 24 }}>
        <Space direction="vertical" size="middle" style={{ width: '100%' }}>
          <Paragraph style={{ marginBottom: 0 }}>
            Required columns: <Text code>project_name</Text>,{' '}
            <Text code>experiment_name</Text>, <Text code>iteration_name</Text>,{' '}
            <Text code>model</Text>, <Text code>tokens_in</Text>, <Text code>tokens_out</Text>,{' '}
            <Text code>started_at</Text>, <Text code>ended_at</Text>.
          </Paragraph>
          <Button
            icon={<DownloadOutlined />}
            onClick={() => downloadMutation.mutate()}
            loading={downloadMutation.isPending}
          >
            Download CSV Template
          </Button>

          <Dragger
            accept=".csv"
            maxCount={1}
            fileList={fileList}
            beforeUpload={(file: RcFile) => {
              const uploadFile: UploadFile = {
                uid: file.uid,
                name: file.name,
                status: 'done',
                originFileObj: file,
              }
              setFileList([uploadFile])
              setResult(null)
              setErrorMessage(null)
              return false
            }}
            onRemove={() => {
              setFileList([])
              setResult(null)
              setErrorMessage(null)
            }}
          >
            <p className="ant-upload-drag-icon">
              <InboxOutlined />
            </p>
            <p className="ant-upload-text">Click or drag a CSV file here</p>
            <p className="ant-upload-hint">Only .csv files are accepted</p>
          </Dragger>

          <Button
            type="primary"
            onClick={handleImport}
            disabled={!selectedFile}
            loading={importMutation.isPending}
          >
            Import
          </Button>
        </Space>
      </Card>

      {errorMessage && (
        <Alert
          type="error"
          message="Import failed"
          description={errorMessage}
          showIcon
          style={{ marginBottom: 24 }}
        />
      )}

      {result && (
        <Card title="Import Results">
          <Space direction="vertical" size="large" style={{ width: '100%' }}>
            {result.message && (
              <Alert type="info" message={result.message} showIcon />
            )}

            <Space wrap>
              <Text>
                <Text strong>{result.successCount}</Text> succeeded
              </Text>
              <Text>
                <Text strong>{result.failureCount}</Text> failed
              </Text>
              <Text>
                <Text strong>{result.totalRows}</Text> total rows
              </Text>
            </Space>

            {result.projects.length > 0 && (
              <Table
                rowKey="projectName"
                columns={projectColumns}
                dataSource={result.projects}
                pagination={false}
                size="small"
              />
            )}

            {result.errors.length > 0 && (
              <Collapse
                items={[
                  {
                    key: 'errors',
                    label: `Failed rows (${result.errors.length})`,
                    children: (
                      <Table<CsvImportError>
                        rowKey={(row) => `${row.rowNumber}-${row.field ?? 'row'}`}
                        columns={errorColumns}
                        dataSource={result.errors}
                        pagination={false}
                        size="small"
                      />
                    ),
                  },
                ]}
              />
            )}

            {result.successCount > 0 && (
              <Space direction="vertical">
                <Button
                  type="primary"
                  icon={<SwapOutlined />}
                  onClick={() => navigate('/comparison')}
                >
                  Compare Results
                </Button>
                <Text type="secondary">
                  Open the Comparison view to select imported iterations alongside platform data.
                </Text>
              </Space>
            )}
          </Space>
        </Card>
      )}
    </div>
  )
}

export default Import
