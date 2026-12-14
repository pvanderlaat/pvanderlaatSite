import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { AdminTelemetryPage } from './AdminTelemetryPage';
import { getAdminElements, getAdminVisitors } from '../../telemetry/api';

jest.mock('react-router-dom', () => ({
    ...jest.requireActual('react-router-dom'),
    useNavigate: () => jest.fn(),
}));

jest.mock('../../telemetry/api', () => {
    const actual = jest.requireActual('../../telemetry/api');
    return { ...actual, getAdminVisitors: jest.fn(), getAdminElements: jest.fn() };
});

const mockedVisitors = getAdminVisitors as jest.Mock;
const mockedElements = getAdminElements as jest.Mock;

const stats = (impressions: number, clicks: number, medianVisibleMs: number | null = 2000) => ({
    impressions, clicks, ctr: impressions ? clicks / impressions : null, viewers: impressions, clickers: clicks, medianVisibleMs,
});

const report = (filter: { path?: string; name?: string; id?: string }) => ({
    from: '2026-11-14', to: '2026-12-13', rawFrom: '2026-09-15',
    path: filter.path ?? null, name: filter.name ?? null, itemId: filter.id ?? null,
    paths: ['/', '/projects'],
    elements: [
        { name: 'project-card', ...stats(5, 0) },
        { name: 'project-open-button', ...stats(4, 1, null) },
    ],
    items: filter.name ? [{ itemId: '9', ...stats(3, 1) }, { itemId: '4', ...stats(2, 0) }] : undefined,
    days: filter.id ? [{ day: '2026-12-13', ...stats(3, 1) }] : undefined,
    sections: filter.path ? [{ name: 'projects-grid', impressions: 2, pageViews: 3, reach: 2 / 3 }] : undefined,
});

beforeEach(() => {
    jest.clearAllMocks();
    mockedVisitors.mockResolvedValue(null);
    mockedElements.mockImplementation((_f: string, _t: string, filter: object) => Promise.resolve(report(filter)));
});

async function openElementsTab() {
    render(<AdminTelemetryPage />);
    fireEvent.click(screen.getByRole('button', { name: 'Elements' }));
    return screen.findByRole('region', { name: 'Elements (all pages)' });
}

describe('Elements tab', () => {
    test('lists every element with impressions, clicks, CTR, viewers and median visible time', async () => {
        const table = await openElementsTab();
        expect(table).toHaveTextContent('project-card');
        expect(table).toHaveTextContent('25%'); // 1 click / 4 impressions
        expect(table).toHaveTextContent('2.0 s');
        expect(mockedElements).toHaveBeenCalledWith(expect.any(String), expect.any(String), {});
    });

    test('filters by page and shows that page\'s scroll depth', async () => {
        await openElementsTab();
        fireEvent.change(screen.getByLabelText('Page'), { target: { value: '/projects' } });
        await waitFor(() => expect(mockedElements).toHaveBeenLastCalledWith(expect.any(String), expect.any(String), { path: '/projects' }));
        const depth = await screen.findByRole('region', { name: /Scroll depth on \/projects/ });
        expect(depth).toHaveTextContent('projects-grid');
        expect(depth).toHaveTextContent('67%');
    });

    test('drills into an element\'s item ids and then one item\'s days', async () => {
        await openElementsTab();
        fireEvent.click(screen.getByRole('button', { name: 'project-open-button' }));
        const items = await screen.findByRole('region', { name: 'project-open-button by item id' });
        expect(items).toHaveTextContent('9');
        fireEvent.click(screen.getByRole('button', { name: '9' }));
        await waitFor(() => expect(mockedElements).toHaveBeenLastCalledWith(
            expect.any(String), expect.any(String), { name: 'project-open-button', id: '9' }));
        expect(await screen.findByText(/project-open-button 9: impressions and clicks per day/)).toBeInTheDocument();
    });
});
