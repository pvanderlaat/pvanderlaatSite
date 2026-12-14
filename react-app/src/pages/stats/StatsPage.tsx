import { useEffect, useState } from 'react';
import { getStatsSummary, NamedCount, StatsSummary } from '../../telemetry/api';
import { BreakdownTable, DailyChart, StatTile } from '../../telemetry/TelemetryViews';
import { LoadingMask } from '../../components/LoadingMask';

const viewsColumns = [
    { label: 'Name', value: (r: NamedCount) => r.name },
    { label: 'Page views', value: (r: NamedCount) => r.views, numeric: true },
];

/** Public /stats: safe aggregates for the last 30 days, from rollups. */
export const StatsPage = () => {
    const [summary, setSummary] = useState<StatsSummary | null>(null);
    const [error, setError] = useState<string | null>(null);

    useEffect(() => {
        getStatsSummary().then(setSummary).catch(() => setError('Stats are unavailable right now.'));
    }, []);

    if (error) return <p className="pt-24 text-center text-gray-400">{error}</p>;
    if (!summary) return <LoadingMask />;

    const visitorDays = summary.days.reduce((sum, d) => sum + d.visitors, 0);
    return (
        <div className="container mx-auto pt-24 pb-8 space-y-6">
            <header>
                <h2 className="text-4xl font-extrabold text-white">Site stats</h2>
                <p className="text-gray-400 mt-1">
                    Last 30 days ({summary.from} to {summary.to}, UTC), updated hourly. No cookies; rows with fewer than
                    3 visitors are grouped into Other.
                </p>
            </header>
            <div className="grid grid-cols-2 gap-4 max-w-md">
                <StatTile label="Page views" value={summary.totalViews} />
                <StatTile label="Daily visitors (sum)" value={visitorDays} />
            </div>
            <DailyChart days={summary.days} title="Page views and visitors per day" />
            <div className="grid md:grid-cols-2 gap-4">
                <BreakdownTable title="Top pages" rows={summary.pages} columns={viewsColumns} />
                <BreakdownTable title="Referrers" rows={summary.referrers} columns={viewsColumns} />
                <BreakdownTable title="Countries" rows={summary.countries} columns={viewsColumns} />
                <BreakdownTable title="Devices" rows={summary.devices} columns={viewsColumns} />
            </div>
        </div>
    );
};
