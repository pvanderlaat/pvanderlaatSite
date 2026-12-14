import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { ResumePage } from './ResumePage';
import GlobalData from '../../globalData/GlobalData';
import { dataLogTags } from '../../telemetry/testTags';

jest.mock('../../globalData/GlobalData', () => ({
    __esModule: true,
    default: {
        getFromGlobalData: jest.fn(),
        hasBearerToken: jest.fn(() => false),
        storeToGlobalData: jest.fn(),
        getBearerToken: jest.fn(() => undefined),
    },
}));

jest.mock('../../callApi/Fetch', () => ({
    makeGetRequest: jest.fn(),
    makePostRequest: jest.fn(),
    getApiPath: jest.fn((key: string) => `/api/${key}`),
}));

const mockedGlobalData = GlobalData as any;

const mockResumeData = {
    name: 'Phillip',
    title: 'Software Engineer',
    shortSummary: 'Building great software.',
    summary: 'Full career summary.',
    experience: [
        {
            experience_id: 1,
            role: 'Senior Engineer',
            company: 'Acme Corp',
            duration: '2020–2023',
            description: 'Led development efforts.',
            order_text: '1',
        },
    ],
    education: [
        {
            education_id: 1,
            degree: 'BS Computer Science',
            school: 'State University',
            duration: '2016–2020',
        },
    ],
    skills: [{ skill_id: 1, label: 'TypeScript' }],
};

const renderPage = () =>
    render(
        <MemoryRouter>
            <ResumePage />
        </MemoryRouter>
    );

describe('ResumePage', () => {
    beforeEach(() => {
        mockedGlobalData.getFromGlobalData.mockReturnValue(mockResumeData);
    });

    test('renders the Resume heading', () => {
        renderPage();
        expect(screen.getByRole('heading', { name: /^resume$/i })).toBeInTheDocument();
    });

    test('renders the Summary section heading', () => {
        renderPage();
        expect(screen.getByText('Summary')).toBeInTheDocument();
    });

    test('renders summary text', () => {
        renderPage();
        expect(screen.getByText('Full career summary.')).toBeInTheDocument();
    });

    test('renders the Experience section with role and company', () => {
        renderPage();
        expect(screen.getByText('Experience')).toBeInTheDocument();
        expect(screen.getByText('Senior Engineer')).toBeInTheDocument();
        expect(screen.getByText('Acme Corp')).toBeInTheDocument();
    });

    test('renders the Education section with degree and school', () => {
        renderPage();
        expect(screen.getByText('Education')).toBeInTheDocument();
        expect(screen.getByText('BS Computer Science')).toBeInTheDocument();
        expect(screen.getByText('State University')).toBeInTheDocument();
    });

    test('renders the Skills section with skill labels', () => {
        renderPage();
        expect(screen.getByText('Skills')).toBeInTheDocument();
        expect(screen.getByText('TypeScript')).toBeInTheDocument();
    });

    test('renders the PDF download button for non-admin users', () => {
        renderPage();
        expect(screen.getByText(/download 1-page pdf/i)).toBeInTheDocument();
    });

    test('shows loading mask when data is not yet available', () => {
        mockedGlobalData.getFromGlobalData.mockReturnValue(null);
        renderPage();
        expect(document.querySelector('.animate-spin')).toBeInTheDocument();
    });

    test('tags the resume sections, experience items and the download button', () => {
        renderPage();
        const tags = dataLogTags();
        expect(tags).toEqual(expect.arrayContaining([
            'resume-header', 'resume-download-button', 'resume-summary', 'resume-experience',
            'resume-education', 'resume-skills',
        ]));
        expect(tags.filter(t => t.startsWith('resume-experience-item#'))).toHaveLength(mockResumeData.experience.length);
    });
});
