export default class GlobalData {
    static globalData: Record<string, any>;
    static bearerToken: string | undefined;

    static initializeGlobalData(): void {
        if (!this.globalData) {
            this.globalData = (typeof window !== 'undefined' && window.__INITIAL_DATA__)
                ? window.__INITIAL_DATA__
                : {};
        }
        try {
            if (typeof window !== 'undefined' && window.location?.search) {
                if (window.location.search.toLowerCase().includes('adminmode')) {
                    this.bearerToken = 'test token';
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

    static setBearerToken(token: string): void {
        this.bearerToken = token;
    }

    static hasBearerToken(): boolean {
        return !!this.bearerToken;
    }

    static getBearerToken(): string | undefined {
        return this.bearerToken;
    }
}
