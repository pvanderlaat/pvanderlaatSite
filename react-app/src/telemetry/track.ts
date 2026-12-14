// Browser beacon (telemetry design, "Beacon"): one small JSON event per route change, plus
// custom events from code, plus impressions and clicks of elements tagged with data-log.
// No cookies or localStorage. Sends nothing at all when the browser signals Global Privacy
// Control or Do Not Track.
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
    startPageView(path);
    const event: Record<string, unknown> = { type: 'web.pageview', path, sw: window.screen?.width, t: Date.now() };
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

// ---- Element impressions and clicks (telemetry design, "Element impressions and clicks") ----
//
// Any element with data-log="name" (and optionally data-log-id="item") is tracked; nothing
// else is. One IntersectionObserver and one MutationObserver cover the whole app, so elements
// are picked up as React mounts them.
//
// Impression: at least 50% of the element on screen (or, for an element taller than the
// screen, at least half the screen filled) for at least 1 second, once per element per page
// view. Its visible time is the total time on screen during the page view, capped at 10
// minutes, so impressions are sent when the page view ends (route change) or the page is hidden.
//
// Click: one capturing listener on document; the nearest tracked ancestor of the target gets
// the click, so a click on an icon inside a button counts for the button.
//
// Batching: items are queued and sent every 5 seconds, plus a final beacon when the page is
// hidden. Each request stays under the server's 2 KB body limit.
//
// Event time: page views and items carry t, when they happened by this browser's clock (a
// click's moment; an impression's start of its first stretch of at least 1 second). The
// server uses t when it is recent, so a batch's items keep their own times.

export const MIN_VISIBLE_MS = 1_000;
export const MAX_VISIBLE_MS = 600_000;
export const BATCH_MS = 5_000;
const MAX_BODY_CHARS = 1_900;

type InteractionItem = {
    kind: 'impression' | 'click';
    name: string;
    id?: string;
    parents?: string[];
    ms?: number;
    t: number;
};

interface ElementState {
    el: Element;
    name: string;
    id?: string;
    parents: string[];
    since: number | null; // start of the current visible stretch
    visibleMs: number;
    qualified: boolean; // had one stretch of at least 1 second
    seenAt: number | null; // start of the first stretch of at least 1 second
    sent: boolean;
}

let interactionsStarted = false;
let currentPath: string | null = null;
let states = new Map<string, ElementState>(); // this page view's elements, by logical key
const elementKeys = new WeakMap<Element, string>();
let anonymousCounter = 0;
const intersecting = new Set<Element>();
let queue: { path: string; item: InteractionItem }[] = [];
let io: IntersectionObserver | null = null;
let mo: MutationObserver | null = null;
let batchTimer: ReturnType<typeof setInterval> | null = null;
let scrollScheduled = false;

/** Same name and item id is the same element, even if React re-mounts it; otherwise per node. */
function keyFor(el: Element): string {
    const id = el.getAttribute('data-log-id');
    if (id) return `${el.getAttribute('data-log')}#${id}`;
    let key = elementKeys.get(el);
    if (!key) {
        key = `${el.getAttribute('data-log')}@${++anonymousCounter}`;
        elementKeys.set(el, key);
    }
    return key;
}

/** Names of tracked ancestors, outermost first. */
function parentNames(el: Element): string[] {
    const names: string[] = [];
    let p = el.parentElement?.closest('[data-log]');
    while (p) {
        names.unshift(p.getAttribute('data-log') ?? '');
        p = p.parentElement?.closest('[data-log]');
    }
    return names;
}

function stateFor(el: Element): ElementState {
    const key = keyFor(el);
    let s = states.get(key);
    if (!s) {
        s = {
            el, name: el.getAttribute('data-log') ?? '', id: el.getAttribute('data-log-id') || undefined,
            parents: parentNames(el), since: null, visibleMs: 0, qualified: false, seenAt: null, sent: false,
        };
        states.set(key, s);
    }
    s.el = el;
    return s;
}

/** At least half of the element on screen, or, if it is taller than the screen, half the screen. */
export function meetsVisibilityRule(el: Element): boolean {
    if (document.visibilityState === 'hidden' || !el.isConnected) return false;
    const r = el.getBoundingClientRect();
    if (r.width <= 0 || r.height <= 0) return false;
    const vw = window.innerWidth;
    const vh = window.innerHeight;
    const h = Math.min(r.bottom, vh) - Math.max(r.top, 0);
    const w = Math.min(r.right, vw) - Math.max(r.left, 0);
    if (h <= 0 || w <= 0) return false;
    if ((h * w) / (r.width * r.height) >= 0.5) return true;
    return r.height > vh && h >= vh / 2;
}

function closeStretch(s: ElementState, now: number): void {
    if (s.since === null) return;
    const stretch = now - s.since;
    if (stretch >= MIN_VISIBLE_MS && !s.qualified) {
        s.qualified = true;
        s.seenAt = s.since;
    }
    s.visibleMs += stretch;
    s.since = null;
}

function update(el: Element, now = Date.now()): void {
    const s = stateFor(el);
    const visible = meetsVisibilityRule(el);
    if (visible && s.since === null) s.since = now;
    else if (!visible) closeStretch(s, now);
}

function observe(el: Element): void {
    io?.observe(el);
}

function scan(root: Node, fn: (el: Element) => void): void {
    if (!(root instanceof Element)) return;
    if (root.hasAttribute('data-log')) fn(root);
    root.querySelectorAll('[data-log]').forEach(fn);
}

/** Queues impressions that qualified and haven't been sent, closing open stretches first. */
function queueImpressions(now: number): void {
    states.forEach(s => {
        closeStretch(s, now);
        if (!s.qualified || s.sent || currentPath === null) return;
        s.sent = true;
        queue.push({
            path: currentPath,
            item: {
                kind: 'impression', name: s.name, id: s.id, parents: s.parents,
                ms: Math.min(s.visibleMs, MAX_VISIBLE_MS), t: s.seenAt ?? now,
            },
        });
    });
}

/** Sends queued items, one web.interaction message per path, split to stay under 2 KB. */
export function flushInteractions(): void {
    if (queue.length === 0) return;
    const byPath = new Map<string, InteractionItem[]>();
    queue.forEach(({ path, item }) => byPath.set(path, [...(byPath.get(path) ?? []), item]));
    queue = [];
    byPath.forEach((items, path) => {
        let batch: InteractionItem[] = [];
        let size = 0;
        const header = JSON.stringify({ type: 'web.interaction', path, items: [] }).length;
        items.forEach(item => {
            const itemSize = JSON.stringify(item).length + 1;
            if (batch.length > 0 && header + size + itemSize > MAX_BODY_CHARS) {
                send({ type: 'web.interaction', path, items: batch });
                batch = [];
                size = 0;
            }
            batch.push(item);
            size += itemSize;
        });
        if (batch.length > 0) send({ type: 'web.interaction', path, items: batch });
    });
}

function onClick(event: Event): void {
    const target = event.target instanceof Element ? event.target : null;
    const el = target?.closest('[data-log]');
    if (!el || currentPath === null) return;
    queue.push({
        path: currentPath,
        item: {
            kind: 'click', name: el.getAttribute('data-log') ?? '', id: el.getAttribute('data-log-id') || undefined,
            parents: parentNames(el), t: Date.now(),
        },
    });
}

function onScrollOrResize(): void {
    if (scrollScheduled) return;
    scrollScheduled = true;
    requestAnimationFrame(() => {
        scrollScheduled = false;
        const now = Date.now();
        intersecting.forEach(el => update(el, now)); // tall elements change without crossing a threshold
    });
}

function onVisibilityChange(): void {
    const now = Date.now();
    if (document.visibilityState === 'hidden') {
        queueImpressions(now);
        flushInteractions();
    } else {
        intersecting.forEach(el => update(el, now));
    }
}

function onPageHide(): void {
    queueImpressions(Date.now());
    flushInteractions();
}

/** Sets up the observers and listeners once. Does nothing under GPC or Do Not Track. */
export function startInteractionTracking(): void {
    if (interactionsStarted || !trackingAllowed() || typeof document === 'undefined') return;
    interactionsStarted = true;
    if (typeof IntersectionObserver !== 'undefined') {
        io = new IntersectionObserver(entries => {
            const now = Date.now();
            entries.forEach(e => {
                if (e.isIntersecting) intersecting.add(e.target);
                else intersecting.delete(e.target);
                update(e.target, now);
            });
        }, { threshold: [0, 0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9, 1] });
        scan(document.body, observe);
        mo = new MutationObserver(records => {
            const now = Date.now();
            records.forEach(r => {
                r.addedNodes.forEach(n => scan(n, observe));
                r.removedNodes.forEach(n => scan(n, el => {
                    if (el.isConnected) return;
                    io?.unobserve(el);
                    intersecting.delete(el);
                    update(el, now); // closes its visible stretch
                }));
            });
        });
        mo.observe(document.body, { childList: true, subtree: true });
        window.addEventListener('scroll', onScrollOrResize, { passive: true });
        window.addEventListener('resize', onScrollOrResize, { passive: true });
    }
    document.addEventListener('click', onClick, true);
    document.addEventListener('visibilitychange', onVisibilityChange);
    window.addEventListener('pagehide', onPageHide);
    batchTimer = setInterval(flushInteractions, BATCH_MS);
}

/** Ends the current page view's impressions and starts a new page view at path. */
function startPageView(path: string): void {
    startInteractionTracking();
    const now = Date.now();
    queueImpressions(now);
    states = new Map();
    currentPath = path;
    intersecting.forEach(el => update(el, now)); // elements still on screen start a new stretch
}

/** For tests. */
export function resetTrackingState(): void {
    lastLocationKey = undefined;
    isFirstPage = true;
    io?.disconnect();
    mo?.disconnect();
    if (batchTimer) clearInterval(batchTimer);
    document.removeEventListener('click', onClick, true);
    document.removeEventListener('visibilitychange', onVisibilityChange);
    window.removeEventListener('pagehide', onPageHide);
    window.removeEventListener('scroll', onScrollOrResize);
    window.removeEventListener('resize', onScrollOrResize);
    io = null;
    mo = null;
    batchTimer = null;
    interactionsStarted = false;
    currentPath = null;
    states = new Map();
    intersecting.clear();
    queue = [];
}
