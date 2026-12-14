import { render, screen, fireEvent } from '@testing-library/react';
import { MemoryRouter, useLocation } from 'react-router-dom';
import { ProjectsPage } from './ProjectsPage';
import GlobalData from '../../globalData/GlobalData';
import { dataLogTags, trackedParents } from '../../telemetry/testTags';

const LocationDisplay = () => {
    const location = useLocation();
    return <div data-testid="location-search">{location.search}</div>;
};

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

const renderPage = (initialUrl = '/projects') =>
    render(
        <MemoryRouter initialEntries={[initialUrl]}>
            <ProjectsPage />
            <LocationDisplay />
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

describe('ProjectsPage — URL-based category filter', () => {
    beforeEach(() => {
        mockedGlobalData.getFromGlobalData.mockReturnValue(mockProjectsData);
    });

    test('reads initial filter from ?category= URL param and shows only matching projects', () => {
        renderPage('/projects?category=Web');
        expect(screen.getByText('Portfolio Site')).toBeInTheDocument();
        expect(screen.queryByText('CLI Tool')).not.toBeInTheDocument();
    });

    test('highlights the button matching the URL param', () => {
        renderPage('/projects?category=Web');
        expect(screen.getByRole('button', { name: 'Web' })).toHaveClass('bg-teal-500');
        expect(screen.getByRole('button', { name: 'All' })).not.toHaveClass('bg-teal-500');
    });

    test('deep link to a different category filters to that category', () => {
        renderPage('/projects?category=Tools');
        expect(screen.getByText('CLI Tool')).toBeInTheDocument();
        expect(screen.queryByText('Portfolio Site')).not.toBeInTheDocument();
    });

    test('All button is active when no category param is present', () => {
        renderPage();
        expect(screen.getByRole('button', { name: 'All' })).toHaveClass('bg-teal-500');
        expect(screen.getByRole('button', { name: 'Web' })).not.toHaveClass('bg-teal-500');
    });

    test('clicking a category button adds ?category= to the URL', () => {
        renderPage();
        fireEvent.click(screen.getByRole('button', { name: 'Web' }));
        expect(screen.getByTestId('location-search')).toHaveTextContent('?category=Web');
    });

    test('clicking All removes the category param from the URL', () => {
        renderPage('/projects?category=Web');
        fireEvent.click(screen.getByRole('button', { name: 'All' }));
        expect(screen.getByTestId('location-search')).toHaveTextContent('');
    });

    test('tags the grid, filters, cards and open buttons for telemetry', () => {
        renderPage();
        expect(dataLogTags()).toEqual([
            'projects-filters', 'project-filter-button#All', 'project-filter-button#Web', 'project-filter-button#Tools',
            'projects-grid',
            'project-card#1', 'project-open-button#1',
            'project-card#2', 'project-open-button#2',
        ]);
        const open = screen.getByText('Portfolio Site').closest('a')!;
        expect(open).toHaveAttribute('data-log', 'project-open-button');
        expect(trackedParents(open)).toEqual(['projects-grid', 'project-card']);
    });
});
