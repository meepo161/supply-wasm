import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ThemeProvider } from '@mui/material/styles';
import { createErpTheme } from '../../theme/createErpTheme';
import { DmsScreen } from './DmsScreen';
import { dmsApi } from './dmsApi';
import type { DocumentDto, DocumentTemplateDto } from './dmsTypes';

vi.mock('./dmsApi', () => ({
  dmsApi: {
    listDocuments: vi.fn(),
    getDocument: vi.fn(),
    createDocument: vi.fn(),
    updateDocument: vi.fn(),
    uploadVersion: vi.fn(),
    approveVersion: vi.fn(),
    activateVersion: vi.fn(),
    cancelVersion: vi.fn(),
    addLink: vi.fn(),
    removeLink: vi.fn(),
    getVersionHistory: vi.fn(),
    getDownloadLog: vi.fn(),
    getDownloadUrl: vi.fn((id: string) => `/api/v1/document-versions/${id}/download`),
    listTemplates: vi.fn(),
    createTemplate: vi.fn(),
  },
}));

const sampleDoc: DocumentDto = {
  id: '101',
  number: 'D-2026-00001',
  name: 'ТЗ на корпус',
  docType: 'TECHNICAL_SPECIFICATION',
  description: 'Техническое задание для производства',
  authorId: '1',
  ownerId: '1',
  status: 'ACTIVE',
  confidentiality: 'INTERNAL',
  retentionUntil: '2030-12-31',
  currentVersionId: '201',
  createdBy: '1',
  createdAt: '2026-12-25T10:00:00Z',
  updatedAt: '2026-12-25T12:00:00Z',
  version: '2',
  versions: [
    {
      id: '201',
      documentId: '101',
      versionNumber: 1,
      status: 'ACTIVE',
      changeReason: null,
      fileId: '301',
      fileName: 'tz_corpus_v1.pdf',
      mimeType: 'application/pdf',
      sizeBytes: '2048',
      sha256: 'a'.repeat(64),
      approvedBy: '1',
      approvedAt: '2026-12-25T11:00:00Z',
      createdBy: '1',
      createdAt: '2026-12-25T10:30:00Z',
      version: '2',
    },
  ],
  links: [
    {
      id: '401',
      documentId: '101',
      linkType: 'PROJECT',
      targetId: '55',
      createdBy: '1',
      createdAt: '2026-12-25T10:45:00Z',
    },
  ],
};

const sampleTemplates: DocumentTemplateDto[] = [
  {
    id: '10',
    code: 'TPL_TZ',
    name: 'Шаблон ТЗ',
    docType: 'TECHNICAL_SPECIFICATION',
    confidentiality: 'INTERNAL',
    description: 'Стандартная форма ТЗ',
    active: true,
    createdBy: '1',
    createdAt: '2026-12-25T09:00:00Z',
  },
];

function renderWithTheme(ui: React.ReactElement) {
  return render(<ThemeProvider theme={createErpTheme('light')}>{ui}</ThemeProvider>);
}

describe('DmsScreen (U027)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(dmsApi.listDocuments).mockResolvedValue({ items: [sampleDoc], nextCursor: null });
    vi.mocked(dmsApi.getDocument).mockResolvedValue(sampleDoc);
    vi.mocked(dmsApi.listTemplates).mockResolvedValue(sampleTemplates);
    vi.mocked(dmsApi.getDownloadLog).mockResolvedValue([]);
  });

  it('renders document registry and opens document card', async () => {
    const user = userEvent.setup();
    renderWithTheme(<DmsScreen />);

    expect(await screen.findByText('D-2026-00001')).toBeInTheDocument();
    expect(screen.getByText('ТЗ на корпус')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Открыть' }));
    await waitFor(() => expect(dmsApi.getDocument).toHaveBeenCalledWith('101'));

    expect(await screen.findByText(/D-2026-00001 — ТЗ на корпус/)).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: /Версии/ }));
    expect(await screen.findByText('tz_corpus_v1.pdf')).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: /Связи/ }));
    expect(await screen.findByText('Проект')).toBeInTheDocument();
    expect(screen.getByText('55')).toBeInTheDocument();
  });

  it('switches to templates tab and renders templates', async () => {
    const user = userEvent.setup();
    renderWithTheme(<DmsScreen />);

    await screen.findByText('D-2026-00001');
    await user.click(screen.getByRole('tab', { name: 'Шаблоны' }));

    expect(await screen.findByText('TPL_TZ')).toBeInTheDocument();
    expect(screen.getByText('Шаблон ТЗ')).toBeInTheDocument();
  });

  it('creates a new document via dialog', async () => {
    const user = userEvent.setup();
    vi.mocked(dmsApi.createDocument).mockResolvedValue({
      ...sampleDoc,
      id: '102',
      number: 'D-2026-00002',
      name: 'Новый договор',
      status: 'DRAFT',
    });

    renderWithTheme(<DmsScreen />);
    await screen.findByText('D-2026-00001');

    await user.click(screen.getByRole('button', { name: 'Создать документ' }));
    const nameInput = await screen.findByLabelText(/Название/);
    await user.type(nameInput, 'Новый договор');
    await user.click(screen.getByRole('button', { name: 'Создать' }));

    await waitFor(() =>
      expect(dmsApi.createDocument).toHaveBeenCalledWith(
        expect.objectContaining({ name: 'Новый договор' }),
      ),
    );
  });
});
