import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getAdminVisitors, NamedCount, UnauthorizedError, VisitorsReport } from '../../telemetry/api';
import { BreakdownTable, DailyChart, percent, StatTile } from '../../telemetry/TelemetryViews';

export const ADMIN_TELEMETRY_PATH = '/admin/telemetry';

const utcDay = (d: Date) => d.toISOString().slice(0, 10);
const daysAgo = (n: number) => utcDay(new Date(Date.now() - n * 86_400_000));

const countColumns = [
    { label: 'Name', value: (r: NamedCount) => r.name },
    { label: 'Views', value: (r: NamedCount) => r.views, numeric: true },
    { label: 'Visitors', value: (r: NamedCount) => r.visitors ?? 0, numeric: true },
];
const sessionColumns = [
    { label: 'Page', value: (r: { name: string }) => r.name },
    { label: 'Sessions', value: (r: { sessions: number }) => r.sessions, numeric: true },
    { label: 'Bounces', value: (r: { bounces: number }) => r.bounces, numeric: true },
];

/** Private /admin/telemetry. Phase 2 has the Visitors tab; later phases add the others. */
export const AdminTelemetryPage = () => {
    const navigate = useNavigate();
    const [from, setFrom] = useState(daysAgo(29));
    const [to, setTo] = useState(daysAgo(0));
    const [report, setReport] = useState<VisitorsReport | null>(null);
    const [error, setError] = useState<string | null>(null);
    const [loading, setLoading] = useState(false);

    const load = useCallback(async (f: string, t: string) => {
        setLoading(true);
        setError(null);
        try {
            setReport(await getAdminVisitors(f, t));
        } catch (e) {
            if (e instanceof UnauthorizedError) {
                navigate('/auth', { state: { from: ADMIN_TELEMETRY_PATH } });
                return;
            }
            setError(e instanceof Error ? e.message : 'Could not load the report');
        } finally {
            setLoading(false);
        }
    }, [navigate]);

    // eslint-disable-next-line react-hooks/exhaustive-deps
    useEffect(() => { load(from, to); }, []);

    return (
        <div className="container mx-auto pt-24 pb-8 space-y-6">
            <header className="flex flex-wrap items-end justify-between gap-4">
                <div>
                    <h2 className="text-4xl font-extrabold text-white">Telemetry</h2>
                    <nav className="mt-3 flex gap-2" aria-label="Telemetry tabs">
                        <span className="px-3 py-1 rounded bg-teal-600 text-white text-sm" aria-current="page">Visitors</span>
                    </nav>
                </div>
                <form
                    className="flex flex-wrap items-end gap-2 text-sm"
                    onSubmit={(e) => { e.preventDefault(); load(from, to); }}
                >
                    <label className="flex flex-col text-gray-400">From (UTC)
                        <input type="date" value={from} max={to} onChange={e => setFrom(e.target.value)}
                            className="bg-gray-800 border border-gray-700 rounded px-2 py-1 text-white" />
                    </label>
                    <label className="flex flex-col text-gray-400">To (UTC)
                        <input type="date" value={to} min={from} onChange={e => setTo(e.target.value)}
                            className="bg-gray-800 border border-gray-700 rounded px-2 py-1 text-white" />
                    </label>
                    <button type="submit" className="bg-teal-500 hover:bg-teal-600 text-white font-bold px-4 py-1.5 rounded">
                        {loading ? 'Loading…' : 'Refresh'}
                    </button>
                </form>
            </header>

            {error && <p className="text-red-400" role="alert">{error}</p>}
            {report && <VisitorsTab report={report} />}
        </div>
    );
};

const VisitorsTab = ({ report }: { report: VisitorsReport }) => {
    const t = report.totals;
    return (
        <div className="space-y-6">
            <div className="grid grid-cols-2 md:grid-cols-3 lg:grid-cols-6 gap-4">
                <StatTile label="Page views" value={t.views} />
                <StatTile label="Unique visitors" value={t.visitors} />
                <StatTile label="Sessions" value={t.sessions} />
                <StatTile label="Bounce rate" value={percent(t.bounceRate)} />
                <StatTile label="Bot share" value={percent(t.botShare)} />
                <StatTile label="Your own views" value={t.ownerViews} />
            </div>
            {report.from < report.rawFrom && (
                <p className="text-sm text-gray-400">
                    Days before {report.rawFrom} come from rollups only: no cities, browsers, entry or exit pages,
                    custom events or hashes.
                </p>
            )}
            <DailyChart days={report.days} title="Page views and visitors per day (UTC)" />
            <div className="grid md:grid-cols-2 xl:grid-cols-3 gap-4">
                <BreakdownTable title="Pages" rows={report.pages} columns={countColumns} />
                <BreakdownTable title="Referrers" rows={report.referrers} columns={countColumns} />
                <BreakdownTable title="Countries" rows={report.countries} columns={countColumns} />
                <BreakdownTable title="Cities" rows={report.cities} columns={countColumns} />
                <BreakdownTable title="Devices" rows={report.devices} columns={countColumns} />
                <BreakdownTable title="Browsers" rows={report.browsers} columns={countColumns} />
                <BreakdownTable title="Operating systems" rows={report.operatingSystems} columns={countColumns} />
                <BreakdownTable title="Entry pages" rows={report.entryPages} columns={sessionColumns} />
                <BreakdownTable title="Exit pages" rows={report.exitPages} columns={sessionColumns} />
                <BreakdownTable
                    title="Custom events"
                    rows={report.customEvents}
                    columns={[
                        { label: 'Event', value: r => r.name },
                        { label: 'Count', value: r => r.count, numeric: true },
                        { label: 'Visitors', value: r => r.visitors, numeric: true },
                    ]}
                />
            </div>
            <BreakdownTable
                title="IP-hash concentration (share of non-owner views, bots included)"
                rows={report.ipHashes}
                columns={[
                    { label: 'ip_hash', value: r => r.ipHash },
                    { label: 'net_hash', value: r => r.netHash },
                    { label: 'Views', value: r => r.views, numeric: true },
                    { label: 'Share', value: r => percent(r.share), numeric: true },
                    { label: 'Visitors', value: r => r.visitors, numeric: true },
                    { label: 'Bot views', value: r => r.botViews, numeric: true },
                ]}
            />
        </div>
    );
};
