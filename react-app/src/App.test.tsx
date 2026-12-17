import { render, screen, waitFor } from '@testing-library/react';
import App from './App';
import GlobalData from './globalData/GlobalData';
import { getAuthStatus } from './callApi/Fetch';

jest.mock('./globalData/GlobalData', () => ({
    __esModule: true,
    default: {
        initializeGlobalData: jest.fn(),
        getFromGlobalData: jest.fn(() => null),
        isSignedIn: jest.fn(() => false),
        setSignedIn: jest.fn(),
        hasServerSignedInState: jest.fn(() => false),
        subscribe: jest.fn(() => () => undefined),
        storeToGlobalData: jest.fn(),
    },
}));

jest.mock('./callApi/Fetch', () => ({
    makeGetRequest: jest.fn(() => new Promise(() => {})),
    getApiPath: jest.fn((key: string) => `/api/${key}`),
    getAuthStatus: jest.fn(() => Promise.resolve(true)),
}));

// CRA resets mock implementations before each test, so set the ones App relies on here.
beforeEach(() => {
    (GlobalData.subscribe as jest.Mock).mockImplementation(() => () => undefined);
    (GlobalData.isSignedIn as jest.Mock).mockReturnValue(false);
    (GlobalData.hasServerSignedInState as jest.Mock).mockReturnValue(false);
    (getAuthStatus as jest.Mock).mockResolvedValue(true);
});

test('renders the navigation bar with Home, Resume, and Projects links', () => {
    render(<App />);
    expect(screen.getByRole('link', { name: /home/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /resume/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /projects/i })).toBeInTheDocument();
});

test('asks the server for the session when the page did not say', async () => {
    render(<App />);
    await waitFor(() => expect(GlobalData.setSignedIn).toHaveBeenCalledWith(true));
    expect(getAuthStatus).toHaveBeenCalled();
});

test('skips the status call when the server already said', () => {
    (GlobalData.hasServerSignedInState as jest.Mock).mockReturnValue(true);
    render(<App />);
    expect(getAuthStatus).not.toHaveBeenCalled();
});
