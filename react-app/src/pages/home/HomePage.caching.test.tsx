import React from 'react';
import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { HomePage } from './HomePage';
import GlobalData from '../../globalData/GlobalData';
import * as ImageCache from '../../callApi/ImageCache';
import headshotImage from '../../headshot.jpeg';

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
}));

jest.mock('../../callApi/ImageCache', () => ({
    lookupCachedImageUrl: jest.fn(),
    getCachedImageUrl: jest.fn(),
}));

const mockedGlobalData = GlobalData as any;
const mockedGetCachedImageUrl = ImageCache.getCachedImageUrl as jest.Mock;
const mockedLookupCachedImageUrl = ImageCache.lookupCachedImageUrl as jest.Mock;

const mockResumeData = {
    name: 'Phillip',
    title: 'Software Engineer',
    shortSummary: 'Building great software.',
    summary: '',
    experience: [],
    education: [],
    skills: [],
};

const renderPage = () => render(<MemoryRouter><HomePage /></MemoryRouter>);

describe('HomePage — headshot image caching', () => {
    beforeEach(() => {
        jest.clearAllMocks();
        mockedGlobalData.getFromGlobalData.mockReturnValue(mockResumeData);
    });

    test('fetches the headshot through the cache on first render', async () => {
        mockedLookupCachedImageUrl.mockReturnValue(null);
        mockedGetCachedImageUrl.mockResolvedValue('blob:http://localhost/headshot');

        renderPage();

        await waitFor(() => {
            expect(screen.getByAltText('Profile')).toBeInTheDocument();
        });
        expect(mockedGetCachedImageUrl).toHaveBeenCalledWith(headshotImage);
        expect(screen.getByAltText('Profile')).toHaveAttribute('src', 'blob:http://localhost/headshot');
    });

    test('uses the cached blob URL on re-mount without calling getCachedImageUrl', () => {
        mockedLookupCachedImageUrl.mockReturnValue('blob:http://localhost/headshot-cached');

        const { unmount } = renderPage();

        expect(screen.getByAltText('Profile')).toHaveAttribute('src', 'blob:http://localhost/headshot-cached');
        expect(mockedGetCachedImageUrl).not.toHaveBeenCalled();

        unmount();
        renderPage();

        expect(mockedGetCachedImageUrl).not.toHaveBeenCalled();
        expect(screen.getByAltText('Profile')).toHaveAttribute('src', 'blob:http://localhost/headshot-cached');
    });
});
