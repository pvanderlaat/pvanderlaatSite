import { render, screen } from '@testing-library/react';
import App from './App';

jest.mock('./globalData/GlobalData', () => ({
    __esModule: true,
    default: {
        initializeGlobalData: jest.fn(),
        getFromGlobalData: jest.fn(() => null),
        hasBearerToken: jest.fn(() => false),
        getBearerToken: jest.fn(() => undefined),
        storeToGlobalData: jest.fn(),
    },
}));

jest.mock('./callApi/Fetch', () => ({
    makeGetRequest: jest.fn(() => new Promise(() => {})),
    getApiPath: jest.fn((key: string) => `/api/${key}`),
}));

test('renders the navigation bar with Home, Resume, and Projects links', () => {
    render(<App />);
    expect(screen.getByRole('link', { name: /home/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /resume/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /projects/i })).toBeInTheDocument();
});
