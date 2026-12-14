import { BATCH_MS, flushInteractions, meetsVisibilityRule, resetTrackingState, trackPageview } from './track';
import GlobalData from '../globalData/GlobalData';

// A controllable IntersectionObserver: tests call fire() to report intersections.
class FakeIO {
    static instance: FakeIO | null = null;
    observed = new Set<Element>();
    constructor(private cb: (entries: Partial<IntersectionObserverEntry>[]) => void) { FakeIO.instance = this; }
    observe(el: Element) { this.observed.add(el); }
    unobserve(el: Element) { this.observed.delete(el); }
    disconnect() { this.observed.clear(); }
    fire(el: Element, isIntersecting: boolean) { this.cb([{ target: el, isIntersecting }]); }
}

const sendBeacon = jest.fn((..._args: unknown[]) => true);
let now = 1_000_000;

/** Places an element at a viewport position; the viewport is 1000 x 800. */
function place(el: Element, top: number, height: number, left = 0, width = 300) {
    el.getBoundingClientRect = () => ({
        top, bottom: top + height, left, right: left + width, height, width, x: left, y: top, toJSON: () => ({}),
    });
}

function addTracked(html: string): HTMLElement {
    const wrapper = document.createElement('div');
    wrapper.innerHTML = html;
    const el = wrapper.firstElementChild as HTMLElement;
    document.body.appendChild(el);
    return el;
}

const blobText = (blob: Blob) => new Promise<string>((resolve) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result));
    reader.readAsText(blob);
});

/** Every interaction item sent so far, with its message's path. */
async function sentItems(): Promise<any[]> {
    const bodies = await Promise.all((sendBeacon.mock.calls as unknown as [string, Blob][]).map(([, b]) => blobText(b)));
    return bodies.map(b => JSON.parse(b)).filter(m => m.type === 'web.interaction')
        .flatMap(m => m.items.map((i: any) => ({ path: m.path, ...i })));
}

function setVisibility(state: 'visible' | 'hidden') {
    Object.defineProperty(document, 'visibilityState', { value: state, configurable: true });
    document.dispatchEvent(new Event('visibilitychange'));
}

beforeEach(() => {
    jest.useFakeTimers();
    now = 1_000_000;
    jest.spyOn(Date, 'now').mockImplementation(() => now);
    sendBeacon.mockClear();
    resetTrackingState();
    document.body.innerHTML = '';
    GlobalData.bearerToken = undefined;
    Object.defineProperty(window.navigator, 'sendBeacon', { value: sendBeacon, configurable: true });
    Object.defineProperty(window.navigator, 'globalPrivacyControl', { value: undefined, configurable: true });
    Object.defineProperty(window.navigator, 'doNotTrack', { value: null, configurable: true });
    Object.defineProperty(window, 'innerWidth', { value: 1000, configurable: true });
    Object.defineProperty(window, 'innerHeight', { value: 800, configurable: true });
    Object.defineProperty(document, 'visibilityState', { value: 'visible', configurable: true });
    (global as any).IntersectionObserver = FakeIO;
    (global as any).requestAnimationFrame = (cb: () => void) => { cb(); return 0; };
});

afterEach(() => {
    resetTrackingState();
    jest.useRealTimers();
    jest.restoreAllMocks();
});

describe('visibility rule', () => {
    test('needs at least half of the element on screen', () => {
        const el = addTracked('<div data-log="a"></div>');
        place(el, 0, 200);
        expect(meetsVisibilityRule(el)).toBe(true);
        place(el, 700, 200); // 100 of 200 px visible: exactly half
        expect(meetsVisibilityRule(el)).toBe(true);
        place(el, 750, 200); // 50 of 200
        expect(meetsVisibilityRule(el)).toBe(false);
        place(el, 900, 200);
        expect(meetsVisibilityRule(el)).toBe(false);
    });

    test('an element taller than the screen counts when it fills half the screen', () => {
        const el = addTracked('<div data-log="a"></div>');
        place(el, 0, 3000); // fills the whole screen but is only 27% visible
        expect(meetsVisibilityRule(el)).toBe(true);
        place(el, 400, 3000); // fills exactly half the screen
        expect(meetsVisibilityRule(el)).toBe(true);
        place(el, 500, 3000); // fills 300 of 800 px
        expect(meetsVisibilityRule(el)).toBe(false);
    });

    test('nothing is visible while the page is hidden', () => {
        const el = addTracked('<div data-log="a"></div>');
        place(el, 0, 200);
        Object.defineProperty(document, 'visibilityState', { value: 'hidden', configurable: true });
        expect(meetsVisibilityRule(el)).toBe(false);
    });
});

describe('impressions', () => {
    test('an element on screen for 1 s gets one impression with its visible time when the page view ends', async () => {
        const grid = addTracked('<div data-log="projects-grid"><div data-log="project-card" data-log-id="9"></div></div>');
        const card = grid.querySelector('[data-log="project-card"]')!;
        place(grid, 0, 600);
        place(card, 0, 200);
        trackPageview('/projects', 'k1');
        FakeIO.instance!.fire(grid, true);
        FakeIO.instance!.fire(card, true);
        now += 2_500;
        trackPageview('/projects/9', 'k2'); // route change ends the page view
        flushInteractions();
        expect(await sentItems()).toEqual([
            { path: '/projects', kind: 'impression', name: 'projects-grid', parents: [], ms: 2_500, t: 1_000_000 },
            { path: '/projects', kind: 'impression', name: 'project-card', id: '9', parents: ['projects-grid'], ms: 2_500, t: 1_000_000 },
        ]);
    });

    test('less than 1 s on screen is not an impression', async () => {
        const el = addTracked('<div data-log="home-hero"></div>');
        place(el, 0, 200);
        trackPageview('/', 'k1');
        FakeIO.instance!.fire(el, true);
        now += 900;
        place(el, 900, 200);
        FakeIO.instance!.fire(el, false);
        trackPageview('/resume', 'k2');
        flushInteractions();
        expect(await sentItems()).toEqual([]);
    });

    test('one impression per element per page view, with total visible time across stretches', async () => {
        const el = addTracked('<div data-log="home-hero"></div>');
        place(el, 0, 200);
        trackPageview('/', 'k1');
        FakeIO.instance!.fire(el, true);
        now += 1_200;
        place(el, 900, 200);
        FakeIO.instance!.fire(el, false);
        now += 5_000; // off screen: not counted
        place(el, 0, 200);
        FakeIO.instance!.fire(el, true);
        now += 300;
        trackPageview('/resume', 'k2');
        flushInteractions();
        const items = await sentItems();
        expect(items).toHaveLength(1);
        expect(items[0].ms).toBe(1_500);
    });

    test('a new page view counts the element again', async () => {
        const el = addTracked('<div data-log="home-hero"></div>');
        place(el, 0, 200);
        trackPageview('/', 'k1');
        FakeIO.instance!.fire(el, true);
        now += 1_000;
        trackPageview('/', 'k2');
        now += 1_000;
        trackPageview('/resume', 'k3');
        flushInteractions();
        expect((await sentItems()).map(i => i.ms)).toEqual([1_000, 1_000]);
    });

    test('caps visible time at 10 minutes', async () => {
        const el = addTracked('<div data-log="home-hero"></div>');
        place(el, 0, 200);
        trackPageview('/', 'k1');
        FakeIO.instance!.fire(el, true);
        now += 3_600_000;
        trackPageview('/resume', 'k2');
        flushInteractions();
        expect((await sentItems())[0].ms).toBe(600_000);
    });

    test('a tall element qualifies by scrolling, without crossing an observer threshold', async () => {
        const el = addTracked('<div data-log="resume-experience"></div>');
        place(el, 700, 5000);
        trackPageview('/resume', 'k1');
        FakeIO.instance!.fire(el, true); // intersecting, but fills only 100 px
        place(el, 0, 5000);
        window.dispatchEvent(new Event('scroll'));
        now += 1_000;
        trackPageview('/', 'k2');
        flushInteractions();
        expect(await sentItems()).toEqual([{ path: '/resume', kind: 'impression', name: 'resume-experience', parents: [], ms: 1_000, t: 1_000_000 }]);
    });

    test('elements added later are picked up by the MutationObserver', async () => {
        trackPageview('/projects', 'k1');
        const el = addTracked('<div data-log="project-card" data-log-id="4"></div>');
        await Promise.resolve(); // MutationObserver callbacks are microtasks
        expect(FakeIO.instance!.observed.has(el)).toBe(true);
    });

    test('hiding the page sends qualified impressions in a final beacon, once', async () => {
        const el = addTracked('<div data-log="home-hero"></div>');
        place(el, 0, 200);
        trackPageview('/', 'k1');
        FakeIO.instance!.fire(el, true);
        now += 1_500;
        setVisibility('hidden');
        expect(await sentItems()).toEqual([{ path: '/', kind: 'impression', name: 'home-hero', parents: [], ms: 1_500, t: 1_000_000 }]);
        setVisibility('visible');
        now += 2_000;
        setVisibility('hidden');
        expect(await sentItems()).toHaveLength(1);
    });
});

describe('event time', () => {
    test('items in one batch keep the times they happened', async () => {
        const hero = addTracked('<div data-log="home-hero"><a data-log="home-projects-button">Go</a></div>');
        place(hero, 0, 200);
        trackPageview('/', 'k1');
        FakeIO.instance!.fire(hero, true);
        now += 400;                               // 0.4 s: too short
        place(hero, 900, 200);
        window.dispatchEvent(new Event('scroll'));
        now += 1_000;
        place(hero, 0, 200);
        window.dispatchEvent(new Event('scroll')); // the stretch that counts starts here
        const seenAt = now;
        now += 1_200;
        (hero.querySelector('a') as Element).dispatchEvent(new MouseEvent('click', { bubbles: true }));
        const firstClick = now;
        now += 3_000;
        (hero.querySelector('a') as Element).dispatchEvent(new MouseEvent('click', { bubbles: true }));
        trackPageview('/projects', 'k2');
        flushInteractions();
        const items = await sentItems();
        expect(items.map(i => [i.kind, i.name, i.t])).toEqual([
            ['click', 'home-projects-button', firstClick],
            ['click', 'home-projects-button', firstClick + 3_000],
            ['impression', 'home-hero', seenAt], // the link was never placed on screen
        ]);
    });
});

describe('clicks', () => {
    test('a click inside a tracked element counts for the nearest one, with its parents', async () => {
        const card = addTracked(
            '<div data-log="projects-grid"><div data-log="project-card" data-log-id="9">'
            + '<a data-log="project-open-button" data-log-id="9"><svg><path id="icon"></path></svg> Open</a></div></div>');
        trackPageview('/projects', 'k1');
        (card.querySelector('#icon') as Element).dispatchEvent(new MouseEvent('click', { bubbles: true }));
        flushInteractions();
        expect(await sentItems()).toEqual([
            { path: '/projects', kind: 'click', name: 'project-open-button', id: '9', parents: ['projects-grid', 'project-card'], t: 1_000_000 },
        ]);
    });

    test('untagged elements are ignored', async () => {
        addTracked('<button id="plain">Go</button>');
        trackPageview('/', 'k1');
        document.getElementById('plain')!.click();
        flushInteractions();
        expect(await sentItems()).toEqual([]);
    });

    test('a click that navigates is recorded on the page it happened on', async () => {
        addTracked('<a id="go" data-log="home-resume-button">Resume</a>');
        trackPageview('/', 'k1');
        document.getElementById('go')!.click();
        trackPageview('/resume', 'k2');
        flushInteractions();
        expect((await sentItems())[0]).toMatchObject({ path: '/', name: 'home-resume-button' });
    });
});

describe('batching', () => {
    test('queued items go out every 5 seconds in one request', async () => {
        addTracked('<a id="a" data-log="home-resume-button"></a>');
        trackPageview('/', 'k1');
        sendBeacon.mockClear(); // the page view
        document.getElementById('a')!.click();
        document.getElementById('a')!.click();
        expect(sendBeacon).not.toHaveBeenCalled();
        jest.advanceTimersByTime(BATCH_MS);
        expect(sendBeacon).toHaveBeenCalledTimes(1);
        expect(await sentItems()).toHaveLength(2);
    });

    test('splits large batches so each request stays under 2 KB', async () => {
        const grid = addTracked('<div data-log="projects-grid"></div>');
        for (let i = 0; i < 60; i++) {
            const card = document.createElement('div');
            card.setAttribute('data-log', 'project-card');
            card.setAttribute('data-log-id', `card-${i}`);
            grid.appendChild(card);
        }
        trackPageview('/projects', 'k1');
        sendBeacon.mockClear();
        grid.querySelectorAll('[data-log="project-card"]').forEach(c => (c as HTMLElement).click());
        flushInteractions();
        const blobs = (sendBeacon.mock.calls as unknown as [string, Blob][]).map(([, b]) => b);
        expect(blobs.length).toBeGreaterThan(1);
        blobs.forEach(b => expect(b.size).toBeLessThanOrEqual(2048));
        expect(await sentItems()).toHaveLength(60);
    });

    test('nothing is tracked under Global Privacy Control', async () => {
        Object.defineProperty(window.navigator, 'globalPrivacyControl', { value: true, configurable: true });
        const el = addTracked('<a id="a" data-log="home-resume-button"></a>');
        place(el, 0, 100);
        trackPageview('/', 'k1');
        el.click();
        jest.advanceTimersByTime(BATCH_MS);
        expect(FakeIO.instance === null || !FakeIO.instance.observed.has(el)).toBe(true);
        expect(sendBeacon).not.toHaveBeenCalled();
    });
});
