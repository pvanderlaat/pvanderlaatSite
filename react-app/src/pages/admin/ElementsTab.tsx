import { ElementsFilter, ElementsReport, ElementStats } from '../../telemetry/api';
import { BreakdownTable, Column, DailyChart, percent } from '../../telemetry/TelemetryViews';

const seconds = (ms: number | null) => (ms === null ? '–' : `${(ms / 1000).toFixed(1)} s`);

function statColumns<T extends ElementStats>(first: Column<T>): Column<T>[] {
    return [
        first,
        { label: 'Impressions', value: r => r.impressions, numeric: true },
        { label: 'Clicks', value: r => r.clicks, numeric: true },
        { label: 'CTR', value: r => (r.ctr === null ? '–' : percent(r.ctr)), numeric: true },
        { label: 'Unique viewers', value: r => r.viewers, numeric: true },
        { label: 'Median visible', value: r => seconds(r.medianVisibleMs), numeric: true },
    ];
}

/**
 * Elements tab: every data-log element, filtered by page, with a drill-down into one element's
 * item ids and one item's days, and the page's section scroll depth.
 */
export const ElementsTab = ({ report, filter, onFilter }: {
    report: ElementsReport;
    filter: ElementsFilter;
    onFilter: (filter: ElementsFilter) => void;
}) => (
    <div className="space-y-6">
        <label className="flex items-center gap-2 text-sm text-gray-400">
            Page
            <select
                value={filter.path ?? ''}
                onChange={e => onFilter({ path: e.target.value || undefined })}
                className="bg-gray-800 border border-gray-700 rounded px-2 py-1 text-white"
            >
                <option value="">All pages</option>
                {report.paths.map(p => <option key={p} value={p}>{p}</option>)}
            </select>
        </label>

        {report.from < report.rawFrom && (
            <p className="text-sm text-gray-400">
                Days before {report.rawFrom} come from daily rollups: unique viewers are added across days and the
                median visible time is approximate. Scroll depth covers {report.rawFrom} onward.
            </p>
        )}

        <BreakdownTable
            title={filter.path ? `Elements on ${filter.path}` : 'Elements (all pages)'}
            rows={report.elements}
            columns={statColumns<ElementStats & { name: string }>({ label: 'Element', value: r => r.name })}
            onSelect={r => onFilter({ path: filter.path, name: r.name })}
            isSelected={r => r.name === filter.name}
            empty="No tracked elements yet"
        />

        {filter.name && report.items && (
            <BreakdownTable
                title={`${filter.name} by item id`}
                rows={report.items}
                columns={statColumns<ElementStats & { itemId: string }>({ label: 'Item id', value: r => r.itemId || '(none)' })}
                onSelect={r => onFilter({ path: filter.path, name: filter.name, id: r.itemId })}
                isSelected={r => r.itemId === filter.id}
            />
        )}

        {filter.name && filter.id !== undefined && report.days && (
            <DailyChart
                days={report.days}
                title={`${filter.name} ${filter.id || '(no id)'}: impressions and clicks per day (UTC)`}
                series={[{ key: 'impressions', label: 'Impressions' }, { key: 'clicks', label: 'Clicks' }]}
            />
        )}

        {filter.path && report.sections && (
            <BreakdownTable
                title={`Scroll depth on ${filter.path} (top-level elements: share of page views that saw them)`}
                rows={report.sections}
                columns={[
                    { label: 'Section', value: r => r.name },
                    {
                        label: 'Reached',
                        value: r => (r.reach === null ? '–' : percent(r.reach)),
                        numeric: true,
                    },
                    { label: 'Impressions', value: r => r.impressions, numeric: true },
                    { label: 'Page views', value: r => r.pageViews, numeric: true },
                ]}
                empty="No sections seen on this page yet"
            />
        )}
    </div>
);
