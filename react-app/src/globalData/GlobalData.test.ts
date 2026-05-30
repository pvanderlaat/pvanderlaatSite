import GlobalData from './GlobalData';

describe('GlobalData', () => {
    beforeEach(() => {
        GlobalData.globalData = {};
        GlobalData.bearerToken = undefined;
    });

    describe('initializeGlobalData', () => {
        test('initializes globalData to empty object when window.__INITIAL_DATA__ is absent', () => {
            delete (window as any).__INITIAL_DATA__;
            GlobalData.initializeGlobalData();
            expect(GlobalData.getGlobalData()).toEqual({});
        });

        test('uses window.__INITIAL_DATA__ when present', () => {
            (window as any).__INITIAL_DATA__ = { resume: { name: 'Phillip' } };
            GlobalData.globalData = undefined as any;
            GlobalData.initializeGlobalData();
            expect(GlobalData.getFromGlobalData('resume')).toEqual({ name: 'Phillip' });
            delete (window as any).__INITIAL_DATA__;
        });

        test('does not reinitialize if globalData is already set', () => {
            GlobalData.globalData = { existing: 'data' };
            (window as any).__INITIAL_DATA__ = { resume: {} };
            GlobalData.initializeGlobalData();
            expect(GlobalData.getFromGlobalData('existing')).toBe('data');
            delete (window as any).__INITIAL_DATA__;
        });

        test('sets bearer token when adminMode is in the URL search string', () => {
            Object.defineProperty(window, 'location', {
                value: { search: '?adminMode=true' },
                writable: true,
            });
            GlobalData.globalData = {};
            GlobalData.initializeGlobalData();
            expect(GlobalData.hasBearerToken()).toBe(true);
            Object.defineProperty(window, 'location', {
                value: { search: '' },
                writable: true,
            });
        });
    });

    describe('storeToGlobalData / getFromGlobalData', () => {
        test('stores and retrieves a value by key', () => {
            GlobalData.storeToGlobalData({ projects: [{ id: 1 }] }, 'projects');
            expect(GlobalData.getFromGlobalData('projects')).toEqual([{ id: 1 }]);
        });

        test('returns undefined for a key that has not been set', () => {
            expect(GlobalData.getFromGlobalData('nonexistent')).toBeUndefined();
        });
    });

    describe('bearer token', () => {
        test('hasBearerToken returns false when no token is set', () => {
            expect(GlobalData.hasBearerToken()).toBe(false);
        });

        test('hasBearerToken returns true after setBearerToken is called', () => {
            GlobalData.setBearerToken('abc123');
            expect(GlobalData.hasBearerToken()).toBe(true);
        });

        test('getBearerToken returns the set token', () => {
            GlobalData.setBearerToken('my-token');
            expect(GlobalData.getBearerToken()).toBe('my-token');
        });

        test('getBearerToken returns undefined when no token is set', () => {
            expect(GlobalData.getBearerToken()).toBeUndefined();
        });
    });
});
