import GlobalData from './GlobalData';

describe('GlobalData', () => {
    beforeEach(() => {
        GlobalData.globalData = {};
        GlobalData.signedIn = false;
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

        test('shows admin controls when adminMode is in the URL search string', () => {
            Object.defineProperty(window, 'location', {
                value: { search: '?adminMode=true' },
                writable: true,
            });
            GlobalData.globalData = {};
            GlobalData.initializeGlobalData();
            expect(GlobalData.isSignedIn()).toBe(true);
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

    describe('signed-in state', () => {
        test('isSignedIn is false by default', () => {
            expect(GlobalData.isSignedIn()).toBe(false);
        });

        test('reads the signed-in flag the server put in the page', () => {
            (window as any).__INITIAL_DATA__ = { signedIn: true };
            GlobalData.globalData = undefined as any;
            GlobalData.initializeGlobalData();
            expect(GlobalData.isSignedIn()).toBe(true);
            expect(GlobalData.hasServerSignedInState()).toBe(true);
            delete (window as any).__INITIAL_DATA__;
        });

        test('hasServerSignedInState is false when the page carried no flag', () => {
            GlobalData.globalData = {};
            expect(GlobalData.hasServerSignedInState()).toBe(false);
        });

        test('setSignedIn notifies subscribers only on change', () => {
            const listener = jest.fn();
            const unsubscribe = GlobalData.subscribe(listener);
            GlobalData.setSignedIn(true);
            GlobalData.setSignedIn(true);
            expect(listener).toHaveBeenCalledTimes(1);
            expect(GlobalData.isSignedIn()).toBe(true);
            unsubscribe();
            GlobalData.setSignedIn(false);
            expect(listener).toHaveBeenCalledTimes(1);
        });
    });
});
