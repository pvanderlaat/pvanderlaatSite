import React from 'react';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { HomePage } from './HomePage';
import GlobalData from '../../globalData/GlobalData';
import { dataLogTags } from '../../telemetry/testTags';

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

jest.mock('../../components/CachedImage', () => ({
    CachedImage: ({ src, ...props }: React.ImgHTMLAttributes<HTMLImageElement> & { src: string }) =>
        <img src={src} {...props} />,
}));

const mockedGlobalData = GlobalData as any;

const mockResumeData = {
    name: 'Phillip',
    title: 'Software Engineer',
    shortSummary: 'Building great software.',
    summary: 'Full career summary.',
    experience: [],
    education: [],
    skills: [],
};

const renderPage = () =>
    render(
        <MemoryRouter>
            <HomePage />
        </MemoryRouter>
    );

describe('HomePage', () => {
    beforeEach(() => {
        mockedGlobalData.getFromGlobalData.mockReturnValue(mockResumeData);
    });

    test('renders greeting with name', () => {
        renderPage();
        expect(screen.getByText(/Hello, I'm Phillip/i)).toBeInTheDocument();
    });

    test('renders title field', () => {
        renderPage();
        expect(screen.getByText('Software Engineer')).toBeInTheDocument();
    });

    test('renders Resume navigation link', () => {
        renderPage();
        expect(screen.getByRole('link', { name: /resume/i })).toBeInTheDocument();
    });

    test('renders My Work navigation link', () => {
        renderPage();
        expect(screen.getByRole('link', { name: /my work/i })).toBeInTheDocument();
    });

    test('renders profile image', () => {
        renderPage();
        expect(screen.getByAltText('Profile')).toBeInTheDocument();
    });

    test('shows loading mask when data is not yet available', () => {
        mockedGlobalData.getFromGlobalData.mockReturnValue(null);
        renderPage();
        expect(document.querySelector('.animate-spin')).toBeInTheDocument();
    });

    test('tags the hero and its two buttons', () => {
        renderPage();
        expect(dataLogTags()).toEqual(['home-hero', 'home-resume-button', 'home-projects-button']);
    });
});
