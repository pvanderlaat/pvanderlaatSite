import GlobalData from '../globalData/GlobalData';
import { getApiPath } from '../callApi/Fetch';

export interface NamedCount {
    name: string;
    views: number;
    visitors?: number;
}

export interface StatsSummary {
    from: string;
    to: string;
    updatedThrough: number;
    totalViews: number;
    days: { day: string; views: number; visitors: number }[];
    pages: NamedCount[];
    referrers: NamedCount[];
    countries: NamedCount[];
    devices: NamedCount[];
}

export interface VisitorsDay {
    day: string;
    views: number;
    visitors: number;
    sessions: number;
    bounces: number;
    botViews: number;
}

export interface VisitorsReport {
    from: string;
    to: string;
    rawFrom: string;
    totals: {
        views: number;
        visitors: number;
        sessions: number;
        bounceRate: number;
        botViews: number;
        botShare: number;
        ownerViews: number;
    };
    days: VisitorsDay[];
    pages: NamedCount[];
    referrers: NamedCount[];
    countries: NamedCount[];
    cities: NamedCount[];
    devices: NamedCount[];
    browsers: NamedCount[];
    operatingSystems: NamedCount[];
    entryPages: { name: string; sessions: number; bounces: number }[];
    exitPages: { name: string; sessions: number; bounces: number }[];
    customEvents: { name: string; count: number; visitors: number }[];
    ipHashes: { ipHash: string; netHash: string; views: number; share: number; visitors: number; botViews: number }[];
}

/** Thrown when an admin call gets 401: the 5-minute token has expired or is missing. */
export class UnauthorizedError extends Error {
    constructor() {
        super('Unauthorized');
        this.name = 'UnauthorizedError';
    }
}

export async function getStatsSummary(): Promise<StatsSummary> {
    const response = await fetch(getApiPath('stats/summary'));
    if (!response.ok) throw new Error(`Stats unavailable (${response.status})`);
    return response.json();
}

export async function getAdminVisitors(from: string, to: string): Promise<VisitorsReport> {
    const token = GlobalData.getBearerToken();
    if (!token) throw new UnauthorizedError();
    const query = new URLSearchParams({ from, to }).toString();
    const response = await fetch(`${getApiPath('admin/telemetry/visitors')}?${query}`, {
        headers: { Authorization: `Bearer ${token}` },
    });
    if (response.status === 401) throw new UnauthorizedError();
    if (!response.ok) throw new Error(`Visitors report unavailable (${response.status})`);
    return response.json();
}
