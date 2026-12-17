import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { AuthPage } from './AuthPage';
import { makeAuthPost, makeLogoutPost } from '../../callApi/Fetch';
import GlobalData from '../../globalData/GlobalData';

const mockNavigate = jest.fn();
let mockLocationState: unknown = null;

jest.mock('react-router-dom', () => ({
    ...jest.requireActual('react-router-dom'),
    useNavigate: () => mockNavigate,
    useLocation: () => ({ state: mockLocationState }),
}));

jest.mock('../../callApi/Fetch', () => ({
    makeAuthPost: jest.fn(),
    makeLogoutPost: jest.fn(() => Promise.resolve()),
}));

jest.mock('../../globalData/GlobalData', () => ({
    __esModule: true,
    default: {
        setSignedIn: jest.fn(),
        isSignedIn: jest.fn(() => false),
    },
}));

const mockedMakeAuthPost = makeAuthPost as jest.Mock;

beforeEach(() => {
    jest.clearAllMocks();
    mockLocationState = null;
    window.alert = jest.fn();
});

describe('AuthPage', () => {
    test('offers to sign out when already signed in', async () => {
        (GlobalData.isSignedIn as jest.Mock).mockReturnValue(true);
        render(<AuthPage />);
        expect(screen.queryByPlaceholderText(/enter password/i)).not.toBeInTheDocument();

        fireEvent.click(screen.getByRole('button', { name: /sign out/i }));

        await waitFor(() => expect(GlobalData.setSignedIn).toHaveBeenCalledWith(false));
        expect(makeLogoutPost).toHaveBeenCalled();
        (GlobalData.isSignedIn as jest.Mock).mockReturnValue(false);
    });

    test('renders the password form', () => {
        render(<AuthPage />);
        expect(screen.getByPlaceholderText(/enter password/i)).toBeInTheDocument();
        expect(screen.getByRole('button', { name: /submit/i })).toBeInTheDocument();
    });

    test('returns to the page that sent you here after authenticating', async () => {
        mockLocationState = { from: '/admin/telemetry' };
        mockedMakeAuthPost.mockResolvedValue(true);
        render(<AuthPage />);

        fireEvent.change(screen.getByPlaceholderText(/enter password/i), {
            target: { value: 'correctpassword' },
        });
        fireEvent.click(screen.getByRole('button', { name: /submit/i }));

        await waitFor(() => expect(mockNavigate).toHaveBeenCalledWith('/admin/telemetry'));
    });

    test('navigates to / on successful authentication', async () => {
        mockedMakeAuthPost.mockResolvedValue(true);
        render(<AuthPage />);

        fireEvent.change(screen.getByPlaceholderText(/enter password/i), {
            target: { value: 'correctpassword' },
        });
        fireEvent.submit(screen.getByRole('button', { name: /submit/i }).closest('form')!);

        await waitFor(() => expect(mockNavigate).toHaveBeenCalledWith('/'));
        expect(GlobalData.setSignedIn).toHaveBeenCalledWith(true);
    });

    test('shows alert on failed authentication (null response)', async () => {
        mockedMakeAuthPost.mockResolvedValue(null);
        render(<AuthPage />);

        fireEvent.change(screen.getByPlaceholderText(/enter password/i), {
            target: { value: 'wrongpassword' },
        });
        fireEvent.submit(screen.getByRole('button', { name: /submit/i }).closest('form')!);

        await waitFor(() => expect(window.alert).toHaveBeenCalledWith('Incorrect password'));
        expect(mockNavigate).not.toHaveBeenCalled();
    });

    test('shows alert on network error', async () => {
        mockedMakeAuthPost.mockRejectedValue(new Error('Network error'));
        render(<AuthPage />);

        fireEvent.change(screen.getByPlaceholderText(/enter password/i), {
            target: { value: 'anypassword' },
        });
        fireEvent.submit(screen.getByRole('button', { name: /submit/i }).closest('form')!);

        await waitFor(() => expect(window.alert).toHaveBeenCalledWith('Incorrect password'));
    });
});
