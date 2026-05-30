import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { ProjectDetailPage } from './ProjectDetailPage';
import GlobalData from '../../globalData/GlobalData';
import { makeGetRequest } from '../../callApi/Fetch';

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
    makePostRequestForProjectImage: jest.fn(),
}));

const mockedGlobalData = GlobalData as any;
const mockedMakeGetRequest = makeGetRequest as jest.Mock;

const mockProjectsData = [
    {
        project_id: 1,
        title: 'Portfolio Site',
        category: 'Web',
        short_description: 'My personal site.',
        long_description: 'Detailed description here.',
        technologies: 'React, TypeScript',
        image_url: '',
    },
];

const renderWithRoute = (projectId: string) =>
    render(
        <MemoryRouter initialEntries={[`/projects/${projectId}`]}>
            <Routes>
                <Route path="/projects/:projectId" element={<ProjectDetailPage />} />
            </Routes>
        </MemoryRouter>
    );

describe('ProjectDetailPage', () => {
    beforeEach(() => {
        jest.clearAllMocks();
        mockedGlobalData.getFromGlobalData.mockReturnValue(mockProjectsData);
    });

    test('renders the project title', () => {
        renderWithRoute('1');
        expect(screen.getByText('Portfolio Site')).toBeInTheDocument();
    });

    test('renders the project category', () => {
        renderWithRoute('1');
        expect(screen.getByText('Web')).toBeInTheDocument();
    });

    test('renders technology tags', () => {
        renderWithRoute('1');
        expect(screen.getByText('React')).toBeInTheDocument();
        expect(screen.getByText('TypeScript')).toBeInTheDocument();
    });

    test('renders the Back to Projects link', () => {
        renderWithRoute('1');
        expect(screen.getByText(/back to projects/i)).toBeInTheDocument();
    });

    test('renders project not found when the ID is not in the fetched data', async () => {
        mockedGlobalData.getFromGlobalData.mockReturnValue(null);
        mockedMakeGetRequest.mockResolvedValue(mockProjectsData);

        renderWithRoute('999');

        await waitFor(() => {
            expect(screen.getByText(/project not found/i)).toBeInTheDocument();
        });
    });

    test('shows loading mask when data is not yet available', () => {
        mockedGlobalData.getFromGlobalData.mockReturnValue(null);
        mockedMakeGetRequest.mockReturnValue(new Promise(() => {})); // never resolves
        renderWithRoute('1');
        expect(document.querySelector('.animate-spin')).toBeInTheDocument();
    });
});
