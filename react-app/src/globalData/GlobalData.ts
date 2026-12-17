export default class GlobalData {
    static globalData: Record<string, any>;
    // Whether this browser holds a valid admin session. The session itself lives in an HttpOnly
    // cookie that scripts can't read, so the server tells us: in the page's initial data, or
    // from /api/authStatus when the page was served without it (the React dev server).
    static signedIn = false;
    private static listeners = new Set<() => void>();

    static initializeGlobalData(): void {
        if (!this.globalData) {
            this.globalData = (typeof window !== 'undefined' && window.__INITIAL_DATA__)
                ? window.__INITIAL_DATA__
                : {};
            if (this.globalData.signedIn === true) {
                this.signedIn = true;
            }
        }
        try {
            if (typeof window !== 'undefined' && window.location?.search) {
                if (window.location.search.toLowerCase().includes('adminmode')) {
                    // Shows the admin controls without a session (the server still rejects edits).
                    this.signedIn = true;
                }
            }
        } catch (e) {
            // ignore issues reading location in exotic environments
        }
    }

    static getGlobalData(): Record<string, any> {
        return this.globalData;
    }

    static getFromGlobalData(key: string): any {
        return this.globalData[key];
    }

    static storeToGlobalData(data: Record<string, any>, key: string): void {
        this.globalData[key] = data[key];
    }

    /** True when the server included the signed-in flag in the page, so no status call is needed. */
    static hasServerSignedInState(): boolean {
        return typeof this.globalData?.signedIn === 'boolean';
    }

    static setSignedIn(signedIn: boolean): void {
        if (this.signedIn === signedIn) return;
        this.signedIn = signedIn;
        this.listeners.forEach(listener => listener());
    }

    static isSignedIn(): boolean {
        return this.signedIn;
    }

    /** For useSyncExternalStore: re-render when the signed-in state changes. */
    static subscribe(listener: () => void): () => void {
        GlobalData.listeners.add(listener);
        return () => {
            GlobalData.listeners.delete(listener);
        };
    }
}
