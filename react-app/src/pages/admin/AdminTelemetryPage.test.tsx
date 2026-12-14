import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { AdminTelemetryPage } from './AdminTelemetryPage';
import { getAdminVisitors, UnauthorizedError } from '../../telemetry/api';

const mockNavigate = jest.fn();

jest.mock('react-router-dom', () => ({
    ...jest.requireActual('react-router-dom'),
    useNavigate: () => mockNavigate,
}));

jest.mock('../../telemetry/api', () => {
    const actual = jest.requireActual('../../telemetry/api');
    return { ...actual, getAdminVisitors: jest.fn() };
});

const mocked = getAdminVisitors as jest.Mock;

const report = {
    from: '2026-11-14',
    to: '2026-12-13',
    rawFrom: '2026-09-15',
    totals: { views: 7, visitors: 4, sessions: 5, bounceRate: 0.6, botViews: 1, botShare: 0.125, ownerViews: 1 },
    days: [{ day: '2026-12-13', views: 7, visitors: 4, sessions: 5, bounces: 3, botViews: 1 }],
    pages: [{ name: '/', views: 4, visitors: 3 }],
    referrers: [],
    countries: [{ name: 'NL', views: 7, visitors: 4 }],
    cities: [{ name: 'Amsterdam', views: 7, visitors: 4 }],
    devices: [],
    browsers: [],
    operatingSystems: [],
    entryPages: [{ name: '/', sessions: 3, bounces: 2 }],
    exitPages: [],
    customEvents: [{ name: 'resume_download', count: 2, visitors: 1 }],
    ipHashes: [{ ipHash: 'abcdef0123456789', netHash: '0123456789abcdef', views: 3, share: 0.375, visitors: 1, botViews: 0 }],
};

beforeEach(() => jest.clearAllMocks());

describe('AdminTelemetryPage', () => {
    test('shows the Visitors tab', async () => {
        mocked.mockResolvedValue(report);
        render(<AdminTelemetryPage />);
        expect(await screen.findByTestId('stat-Page views')).toHaveTextContent('7');
        expect(screen.getByTestId('stat-Bounce rate')).toHaveTextContent('60%');
        expect(screen.getByTestId('stat-Bot share')).toHaveTextContent('13%');
        expect(screen.getByRole('region', { name: 'Cities' })).toHaveTextContent('Amsterdam');
        expect(screen.getByRole('region', { name: 'Custom events' })).toHaveTextContent('resume_download');
        expect(screen.getByText('abcdef0123456789')).toBeInTheDocument();
        expect(screen.getByText('38%')).toBeInTheDocument();
    });

    test('requests the last 30 days by default and reloads with the chosen range', async () => {
        mocked.mockResolvedValue(report);
        render(<AdminTelemetryPage />);
        await screen.findByTestId('stat-Page views');
        const [from, to] = mocked.mock.calls[0];
        expect((Date.parse(to) - Date.parse(from)) / 86_400_000).toBe(29);

        fireEvent.change(screen.getByLabelText('From (UTC)'), { target: { value: '2026-12-01' } });
        fireEvent.change(screen.getByLabelText('To (UTC)'), { target: { value: '2026-12-05' } });
        fireEvent.click(screen.getByRole('button', { name: /refresh/i }));
        await waitFor(() => expect(mocked).toHaveBeenLastCalledWith('2026-12-01', '2026-12-05'));
    });

    test('sends you to /auth, and back here afterwards, when the token has expired', async () => {
        mocked.mockRejectedValue(new UnauthorizedError());
        render(<AdminTelemetryPage />);
        await waitFor(() => expect(mockNavigate).toHaveBeenCalledWith('/auth', { state: { from: '/admin/telemetry' } }));
    });

    test('shows other errors in place', async () => {
        mocked.mockRejectedValue(new Error('Visitors report unavailable (503)'));
        render(<AdminTelemetryPage />);
        expect(await screen.findByRole('alert')).toHaveTextContent('503');
    });
});
