import { render, screen } from '@testing-library/react';
import { StatsPage } from './StatsPage';
import { getStatsSummary } from '../../telemetry/api';

jest.mock('../../telemetry/api', () => ({
    getStatsSummary: jest.fn(),
}));

const mocked = getStatsSummary as jest.Mock;

const summary = {
    from: '2026-11-14',
    to: '2026-12-13',
    updatedThrough: 0,
    totalViews: 42,
    days: [
        { day: '2026-12-12', views: 30, visitors: 10 },
        { day: '2026-12-13', views: 12, visitors: 5 },
    ],
    pages: [{ name: '/projects', views: 30 }, { name: 'Other', views: 12 }],
    referrers: [{ name: '(direct)', views: 42 }],
    countries: [{ name: 'US', views: 42 }],
    devices: [],
};

beforeEach(() => jest.clearAllMocks());

describe('StatsPage', () => {
    test('shows totals and the breakdown tables', async () => {
        mocked.mockResolvedValue(summary);
        render(<StatsPage />);
        expect(await screen.findByText('Site stats')).toBeInTheDocument();
        expect(screen.getByTestId('stat-Page views')).toHaveTextContent('42');
        expect(screen.getByTestId('stat-Daily visitors (sum)')).toHaveTextContent('15');
        expect(screen.getByRole('region', { name: 'Top pages' })).toHaveTextContent('/projects');
        expect(screen.getByRole('region', { name: 'Top pages' })).toHaveTextContent('Other');
        expect(screen.getByRole('region', { name: 'Devices' })).toHaveTextContent('No data yet');
    });

    test('has a table view of the daily chart', async () => {
        mocked.mockResolvedValue(summary);
        render(<StatsPage />);
        expect(await screen.findByText('Table view')).toBeInTheDocument();
        expect(screen.getByText('2026-12-12')).toBeInTheDocument();
    });

    test('shows a message when stats are unavailable', async () => {
        mocked.mockRejectedValue(new Error('503'));
        render(<StatsPage />);
        expect(await screen.findByText(/unavailable/i)).toBeInTheDocument();
    });
});
