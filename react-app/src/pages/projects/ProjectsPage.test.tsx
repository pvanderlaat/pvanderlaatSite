import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { ProjectsPage } from './ProjectsPage';
import GlobalData from '../../globalData/GlobalData';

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
}));

const mockedGlobalData = GlobalData as any;

const mockProjectsData = [
    {
        project_id: 1,
        title: 'Portfolio Site',
        category: 'Web',
        short_description: 'My personal site.',
        long_description: 'Detailed description.',
        technologies: 'React, TypeScript',
        image_url: '',
    },
    {
        project_id: 2,
        title: 'CLI Tool',
        category: 'Tools',
        short_description: 'A handy CLI.',
        long_description: 'More details.',
        technologies: 'Go',
        image_url: '',
    },
];

const renderPage = () =>
    render(
        <MemoryRouter>
            <ProjectsPage />
        </MemoryRouter>
    );

describe('ProjectsPage', () => {
    beforeEach(() => {
        mockedGlobalData.getFromGlobalData.mockReturnValue(mockProjectsData);
    });

    test('renders the Projects heading', () => {
        renderPage();
        expect(screen.getByRole('heading', { name: /projects/i })).toBeInTheDocument();
    });

    test('renders a card for each project', () => {
        renderPage();
        expect(screen.getByText('Portfolio Site')).toBeInTheDocument();
        expect(screen.getByText('CLI Tool')).toBeInTheDocument();
    });

    test('renders short descriptions', () => {
        renderPage();
        expect(screen.getByText('My personal site.')).toBeInTheDocument();
        expect(screen.getByText('A handy CLI.')).toBeInTheDocument();
    });

    test('renders All filter button plus one button per unique category', () => {
        renderPage();
        expect(screen.getByRole('button', { name: 'All' })).toBeInTheDocument();
        expect(screen.getByRole('button', { name: 'Web' })).toBeInTheDocument();
        expect(screen.getByRole('button', { name: 'Tools' })).toBeInTheDocument();
    });

    test('filters projects when a category button is clicked', () => {
        renderPage();
        fireEvent.click(screen.getByRole('button', { name: 'Web' }));
        expect(screen.getByText('Portfolio Site')).toBeInTheDocument();
        expect(screen.queryByText('CLI Tool')).not.toBeInTheDocument();
    });

    test('restores all projects when All filter is clicked after filtering', () => {
        renderPage();
        fireEvent.click(screen.getByRole('button', { name: 'Web' }));
        fireEvent.click(screen.getByRole('button', { name: 'All' }));
        expect(screen.getByText('Portfolio Site')).toBeInTheDocument();
        expect(screen.getByText('CLI Tool')).toBeInTheDocument();
    });

    test('shows loading mask when data is not yet available', () => {
        mockedGlobalData.getFromGlobalData.mockReturnValue(null);
        renderPage();
        expect(document.querySelector('.animate-spin')).toBeInTheDocument();
    });
});
