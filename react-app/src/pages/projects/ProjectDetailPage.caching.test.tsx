import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Routes, Route } from 'react-router-dom';
import { ProjectDetailPage } from './ProjectDetailPage';
import GlobalData from '../../globalData/GlobalData';
import * as ImageCache from '../../callApi/ImageCache';

// These tests use the real CachedImage component and mock ImageCache directly,
// so we can assert on cache hit vs miss behaviour without a network call.

jest.mock('../../globalData/GlobalData', () => ({
    __esModule: true,
    default: {
        getFromGlobalData: jest.fn(),
        hasBearerToken: jest.fn(() => false),
        storeToGlobalData: jest.fn(),
        getBearerToken: jest.fn(() => undefined),
        initializeGlobalData: jest.fn(),
    },
}));

jest.mock('../../callApi/Fetch', () => ({
    makeGetRequest: jest.fn(),
    makePostRequestForProjectImage: jest.fn(),
}));

jest.mock('../../callApi/ImageCache', () => ({
    lookupCachedImageUrl: jest.fn(),
    getCachedImageUrl: jest.fn(),
}));

const mockedGlobalData = GlobalData as any;
const mockedGetCachedImageUrl = ImageCache.getCachedImageUrl as jest.Mock;
const mockedLookupCachedImageUrl = ImageCache.lookupCachedImageUrl as jest.Mock;

const projectWithImage = {
    project_id: 1,
    title: 'Portfolio Site',
    category: 'Web',
    short_description: 'My personal site.',
    long_description: 'Detailed description here.',
    technologies: 'React, TypeScript',
    image_url: 'https://example.com/project-image.jpg',
};

const renderPage = () =>
    render(
        <MemoryRouter initialEntries={['/projects/1']}>
            <Routes>
                <Route path="/projects/:projectId" element={<ProjectDetailPage />} />
            </Routes>
        </MemoryRouter>
    );

describe('ProjectDetailPage — project image caching', () => {
    beforeEach(() => {
        jest.clearAllMocks();
        mockedGlobalData.getFromGlobalData.mockReturnValue([projectWithImage]);
    });

    test('fetches the project image through the cache on first visit', async () => {
        mockedLookupCachedImageUrl.mockReturnValue(null);
        mockedGetCachedImageUrl.mockResolvedValue('blob:http://localhost/project-img');

        renderPage();

        await waitFor(() => {
            expect(screen.getByRole('img', { name: 'Portfolio Site' })).toBeInTheDocument();
        });
        expect(mockedGetCachedImageUrl).toHaveBeenCalledWith('https://example.com/project-image.jpg');
        expect(screen.getByRole('img', { name: 'Portfolio Site' })).toHaveAttribute(
            'src',
            'blob:http://localhost/project-img'
        );
    });

    test('uses the cached blob URL on re-mount without calling getCachedImageUrl', () => {
        mockedLookupCachedImageUrl.mockReturnValue('blob:http://localhost/project-img-cached');

        const { unmount } = renderPage();

        expect(screen.getByRole('img', { name: 'Portfolio Site' })).toHaveAttribute(
            'src',
            'blob:http://localhost/project-img-cached'
        );
        expect(mockedGetCachedImageUrl).not.toHaveBeenCalled();

        unmount();
        renderPage();

        expect(mockedGetCachedImageUrl).not.toHaveBeenCalled();
        expect(screen.getByRole('img', { name: 'Portfolio Site' })).toHaveAttribute(
            'src',
            'blob:http://localhost/project-img-cached'
        );
    });
});
