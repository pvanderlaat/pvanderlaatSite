// Browser beacon (telemetry design, "Beacon"): one small JSON event per route change, plus
// custom events from code. No cookies or localStorage. Sends nothing at all when the browser
// signals Global Privacy Control or Do Not Track.
import GlobalData from '../globalData/GlobalData';
import { getApiPath } from '../callApi/Fetch';

export type EventProps = Record<string, string | number | boolean>;

let lastLocationKey: string | undefined;
let isFirstPage = true;

export function trackingAllowed(): boolean {
    const nav = navigator as Navigator & { globalPrivacyControl?: boolean };
    return !(nav.globalPrivacyControl === true || nav.doNotTrack === '1');
}

function send(event: Record<string, unknown>): void {
    if (!trackingAllowed()) return;
    const url = getApiPath('t/e');
    const body = JSON.stringify(event);
    const token = GlobalData.getBearerToken();
    try {
        // sendBeacon can't carry an Authorization header, so while an admin token is held
        // the event goes by fetch with keepalive and the server tags it is_owner.
        if (token || typeof navigator.sendBeacon !== 'function') {
            const headers: Record<string, string> = { 'Content-Type': 'text/plain' };
            if (token) headers.Authorization = `Bearer ${token}`;
            fetch(url, { method: 'POST', keepalive: true, headers, body }).catch(() => undefined);
        } else {
            navigator.sendBeacon(url, new Blob([body], { type: 'text/plain' }));
        }
    } catch {
        // Telemetry must never break the page.
    }
}

/** Records a page view. locationKey dedupes re-renders (and StrictMode's double effects). */
export function trackPageview(path: string, locationKey?: string): void {
    if (locationKey !== undefined && locationKey === lastLocationKey) return;
    lastLocationKey = locationKey;
    const event: Record<string, unknown> = { type: 'web.pageview', path, sw: window.screen?.width };
    if (isFirstPage) {
        if (document.referrer) event.referrer = document.referrer;
        const utm = new URLSearchParams(window.location.search).get('utm_source');
        if (utm) event.utm_source = utm;
    }
    isFirstPage = false;
    send(event);
}

/** Records a custom event, e.g. track('project_click', { projectId: 9 }). Names: a-z, 0-9, _ and -. */
export function track(name: string, props?: EventProps): void {
    send({ type: 'web.event', path: window.location.pathname, name, props });
}

/** For tests. */
export function resetTrackingState(): void {
    lastLocationKey = undefined;
    isFirstPage = true;
}
