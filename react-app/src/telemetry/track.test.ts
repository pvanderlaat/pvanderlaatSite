import { resetTrackingState, track, trackingAllowed, trackPageview } from './track';
import GlobalData from '../globalData/GlobalData';

const sendBeacon = jest.fn(() => true);
const fetchMock = jest.fn(() => Promise.resolve({ ok: true }));

// jsdom's Blob has no text(), so read it with FileReader.
const blobText = (blob: Blob) => new Promise<string>((resolve) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result));
    reader.readAsText(blob);
});

async function sentBodies(): Promise<any[]> {
    const calls = sendBeacon.mock.calls as unknown as [string, Blob][];
    return Promise.all(calls.map(async ([, blob]) => JSON.parse(await blobText(blob))));
}

function setNavigator(props: Record<string, unknown>) {
    for (const [k, v] of Object.entries(props)) {
        Object.defineProperty(window.navigator, k, { value: v, configurable: true, writable: true });
    }
}

beforeEach(() => {
    jest.clearAllMocks();
    resetTrackingState();
    GlobalData.signedIn = false;
    setNavigator({ sendBeacon, globalPrivacyControl: undefined, doNotTrack: null });
    (global as any).fetch = fetchMock;
    Object.defineProperty(document, 'referrer', { value: 'https://news.example.com/post?id=1', configurable: true });
    window.history.pushState({}, '', '/projects?utm_source=newsletter');
});

describe('track.ts', () => {
    test('sends a page view with sendBeacon as text/plain JSON', async () => {
        trackPageview('/projects', 'k1');
        expect(sendBeacon).toHaveBeenCalledTimes(1);
        const [url, blob] = sendBeacon.mock.calls[0] as unknown as [string, Blob];
        expect(url).toMatch(/\/api\/t\/e$/);
        expect(blob.type).toBe('text/plain');
        const [body] = await sentBodies();
        expect(body).toMatchObject({ type: 'web.pageview', path: '/projects', referrer: 'https://news.example.com/post?id=1', utm_source: 'newsletter' });
        expect(typeof body.sw).toBe('number');
    });

    test('a page view carries its own time, t, in epoch ms', async () => {
        jest.spyOn(Date, 'now').mockReturnValue(1_765_720_000_000);
        trackPageview('/projects', 'k1');
        const [body] = await sentBodies();
        expect(body.t).toBe(1_765_720_000_000);
        jest.restoreAllMocks();
        expect(fetchMock).not.toHaveBeenCalled();
    });

    test('sends the referrer and UTM source on the first page only', async () => {
        trackPageview('/projects', 'k1');
        trackPageview('/resume', 'k2');
        const [, second] = await sentBodies();
        expect(second.path).toBe('/resume');
        expect(second.referrer).toBeUndefined();
        expect(second.utm_source).toBeUndefined();
    });

    test('sends one page view per location, even if effects run twice', () => {
        trackPageview('/', 'same');
        trackPageview('/', 'same');
        expect(sendBeacon).toHaveBeenCalledTimes(1);
        trackPageview('/', 'new-key');
        expect(sendBeacon).toHaveBeenCalledTimes(2);
    });

    test('sends custom events with a name and properties', async () => {
        track('project_click', { projectId: 9 });
        const [body] = await sentBodies();
        expect(body).toEqual({ type: 'web.event', path: '/projects', name: 'project_click', props: { projectId: 9 } });
    });

    test('uses sendBeacon even when signed in: the session cookie lets the server tag is_owner', () => {
        GlobalData.setSignedIn(true);
        trackPageview('/', 'k1');
        expect(sendBeacon).toHaveBeenCalledTimes(1);
        expect(fetchMock).not.toHaveBeenCalled();
    });

    test('falls back to fetch with keepalive and the cookie when sendBeacon is missing', () => {
        setNavigator({ sendBeacon: undefined });
        trackPageview('/', 'k1');
        expect(fetchMock).toHaveBeenCalledTimes(1);
        const [, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit];
        expect(init).toMatchObject({ method: 'POST', keepalive: true, credentials: 'include' });
    });

    test.each([
        ['Global Privacy Control', { globalPrivacyControl: true }],
        ['Do Not Track', { doNotTrack: '1' }],
    ])('sends nothing when the browser signals %s', (_, signal) => {
        setNavigator(signal);
        expect(trackingAllowed()).toBe(false);
        trackPageview('/', 'k1');
        track('resume_download');
        expect(sendBeacon).not.toHaveBeenCalled();
        expect(fetchMock).not.toHaveBeenCalled();
    });

    test('never throws if sending fails', () => {
        sendBeacon.mockImplementationOnce(() => { throw new Error('blocked'); });
        expect(() => trackPageview('/', 'k1')).not.toThrow();
    });
});
