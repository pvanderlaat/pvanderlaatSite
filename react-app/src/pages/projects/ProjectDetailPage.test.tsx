import React from 'react';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { ProjectDetailPage, buildBackTo } from './ProjectDetailPage';
import GlobalData from '../../globalData/GlobalData';
import { makeGetRequest } from '../../callApi/Fetch';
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
    makePostRequestForProjectImage: jest.fn(),
}));

jest.mock('../../components/CachedImage', () => ({
    CachedImage: ({ src, ...props }: React.ImgHTMLAttributes<HTMLImageElement> & { src: string }) =>
        <img src={src} {...props} />,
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

describe('ProjectDetailPage — image loading placeholder', () => {
    const projectWithImage = {
        project_id: 1,
        title: 'Portfolio Site',
        category: 'Web',
        short_description: 'My personal site.',
        long_description: 'Detailed description here.',
        technologies: 'React, TypeScript',
        image_url: 'https://example.com/image.jpg',
    };

    beforeEach(() => {
        jest.clearAllMocks();
        mockedGlobalData.getFromGlobalData.mockReturnValue([projectWithImage]);
    });

    test('shows shimmer placeholder while image is loading', () => {
        renderWithRoute('1');
        expect(document.querySelector('.animate-pulse')).toBeInTheDocument();
    });

    test('image is hidden before it loads', () => {
        renderWithRoute('1');
        const img = screen.getByRole('img', { name: 'Portfolio Site' });
        expect(img).toHaveClass('opacity-0');
    });

    test('shimmer disappears and image becomes visible after onLoad fires', () => {
        renderWithRoute('1');
        const img = screen.getByRole('img', { name: 'Portfolio Site' });
        fireEvent.load(img);
        expect(document.querySelector('.animate-pulse')).not.toBeInTheDocument();
        expect(img).toHaveClass('opacity-100');
    });

    test('shimmer disappears on image error so the page does not spin forever', () => {
        renderWithRoute('1');
        const img = screen.getByRole('img', { name: 'Portfolio Site' });
        fireEvent.error(img);
        expect(document.querySelector('.animate-pulse')).not.toBeInTheDocument();
    });

    test('no shimmer or image element when project has no image_url', () => {
        mockedGlobalData.getFromGlobalData.mockReturnValue([
            { ...projectWithImage, image_url: '' },
        ]);
        renderWithRoute('1');
        expect(document.querySelector('.animate-pulse')).not.toBeInTheDocument();
        expect(screen.queryByRole('img', { name: 'Portfolio Site' })).not.toBeInTheDocument();
    });
});

describe('buildBackTo', () => {
    test('returns /projects when state is null', () => {
        expect(buildBackTo(null)).toBe('/projects');
    });

    test('returns /projects when state is undefined', () => {
        expect(buildBackTo(undefined)).toBe('/projects');
    });

    test('returns /projects when state has no category', () => {
        expect(buildBackTo({})).toBe('/projects');
    });

    test('returns /projects?category=X when state carries a category', () => {
        expect(buildBackTo({ category: 'Web' })).toBe('/projects?category=Web');
    });

    test('URL-encodes the category value', () => {
        expect(buildBackTo({ category: 'Mobile Apps' })).toBe('/projects?category=Mobile%20Apps');
    });

    test('tags the back button and the page sections with the project id', () => {
        mockedGlobalData.getFromGlobalData.mockReturnValue(mockProjectsData);
        renderWithRoute('1');
        expect(dataLogTags()).toEqual(['project-back-button#1', 'project-description#1', 'project-technologies#1']);
    });
});
