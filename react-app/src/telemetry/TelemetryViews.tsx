// Shared pieces of the /stats and /admin/telemetry pages.
import { CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';

// Validated for the site's dark surface (#1f2937): lightness band, CVD and contrast all pass.
const SERIES_VIEWS = '#00a888';
const SERIES_VISITORS = '#e76624';
const GRID = '#374151';
const AXIS_TEXT = '#9ca3af';

const shortDay = (day: string) =>
    new Date(`${day}T00:00:00Z`).toLocaleDateString('en-US', { month: 'short', day: 'numeric', timeZone: 'UTC' });

export const StatTile = ({ label, value }: { label: string; value: string | number }) => (
    <div className="bg-gray-800 rounded-lg p-4 border border-gray-700">
        <div className="text-sm text-gray-400">{label}</div>
        <div className="text-2xl font-bold text-white mt-1" data-testid={`stat-${label}`}>{value}</div>
    </div>
);

export interface DailyPoint {
    day: string;
    views: number;
    visitors: number;
}

export interface Series {
    key: string;
    label: string;
}

const SERIES_COLORS = [SERIES_VIEWS, SERIES_VISITORS];
const VISITOR_SERIES: Series[] = [{ key: 'views', label: 'Page views' }, { key: 'visitors', label: 'Visitors' }];

/**
 * Counts per UTC day: one axis (all series are counts, at most two), legend, hover tooltip,
 * and a table view. Defaults to page views and visitors.
 */
export function DailyChart<T extends { day: string }>({ days, title, series }: { days: T[]; title: string; series?: Series[] }) {
    const lines = series ?? VISITOR_SERIES;
    const value = (row: T, key: string) => (row as unknown as Record<string, number>)[key] ?? 0;
    return (
        <section className="bg-gray-800 rounded-lg p-4 border border-gray-700">
            <h3 className="text-lg font-semibold text-white mb-2">{title}</h3>
            <div style={{ width: '100%', height: 260 }}>
                <ResponsiveContainer>
                    <LineChart data={days} margin={{ top: 8, right: 16, bottom: 0, left: 0 }}>
                        <CartesianGrid stroke={GRID} strokeDasharray="2 4" vertical={false} />
                        <XAxis dataKey="day" tickFormatter={shortDay} stroke={GRID} tick={{ fill: AXIS_TEXT, fontSize: 12 }} minTickGap={24} />
                        <YAxis allowDecimals={false} stroke={GRID} tick={{ fill: AXIS_TEXT, fontSize: 12 }} width={40} />
                        <Tooltip
                            labelFormatter={(d) => shortDay(String(d))}
                            contentStyle={{ background: '#111827', border: `1px solid ${GRID}`, color: '#f3f4f6' }}
                            itemStyle={{ color: '#e5e7eb' }}
                            cursor={{ stroke: AXIS_TEXT, strokeWidth: 1 }}
                        />
                        <Legend formatter={(v) => <span style={{ color: '#e5e7eb' }}>{v}</span>} />
                        {lines.map((l, i) => (
                            <Line key={l.key} type="linear" dataKey={l.key} name={l.label} stroke={SERIES_COLORS[i % SERIES_COLORS.length]}
                                strokeWidth={2} dot={false} activeDot={{ r: 4 }} isAnimationActive={false} />
                        ))}
                    </LineChart>
                </ResponsiveContainer>
            </div>
            <details className="mt-2 text-sm text-gray-400">
                <summary className="cursor-pointer">Table view</summary>
                <table className="w-full mt-2">
                    <thead>
                        <tr className="text-left"><th>Day</th>{lines.map(l => <th key={l.key} className="text-right">{l.label}</th>)}</tr>
                    </thead>
                    <tbody>
                        {days.map(d => (
                            <tr key={d.day}><td>{d.day}</td>{lines.map(l => <td key={l.key} className="text-right">{value(d, l.key)}</td>)}</tr>
                        ))}
                    </tbody>
                </table>
            </details>
        </section>
    );
}

export interface Column<T> {
    label: string;
    value: (row: T) => string | number;
    numeric?: boolean;
}

/** A titled table; the first column is the row's name. */
export function BreakdownTable<T>({ title, rows, columns, empty = 'No data yet', onSelect, isSelected }: {
    title: string;
    rows: T[];
    columns: Column<T>[];
    empty?: string;
    /** Makes the first column a button that selects the row (drill-down). */
    onSelect?: (row: T) => void;
    isSelected?: (row: T) => boolean;
}) {
    return (
        <section className="bg-gray-800 rounded-lg p-4 border border-gray-700" aria-label={title}>
            <h3 className="text-lg font-semibold text-white mb-2">{title}</h3>
            {rows.length === 0 ? (
                <p className="text-sm text-gray-500">{empty}</p>
            ) : (
                <table className="w-full text-sm">
                    <thead>
                        <tr className="text-gray-400 text-left">
                            {columns.map(c => <th key={c.label} className={c.numeric ? 'text-right font-normal' : 'font-normal'}>{c.label}</th>)}
                        </tr>
                    </thead>
                    <tbody>
                        {rows.map((r, i) => (
                            <tr key={i} className={`border-t border-gray-700 ${isSelected?.(r) ? 'bg-gray-700' : ''}`}>
                                {columns.map((c, ci) => (
                                    <td key={c.label} className={`py-1 ${c.numeric ? 'text-right tabular-nums' : 'break-all'}`}>
                                        {ci === 0 && onSelect ? (
                                            <button type="button" onClick={() => onSelect(r)} className="text-teal-400 hover:underline text-left">
                                                {c.value(r)}
                                            </button>
                                        ) : c.value(r)}
                                    </td>
                                ))}
                            </tr>
                        ))}
                    </tbody>
                </table>
            )}
        </section>
    );
}

export const percent = (x: number) => `${(x * 100).toFixed(x > 0 && x < 0.1 ? 1 : 0)}%`;
