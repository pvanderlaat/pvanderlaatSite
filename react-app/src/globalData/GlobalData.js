export default class GlobalData {
    static globalData;
    static bearerToken;
    static initializeGlobalData() {
        if (!this.globalData) {
            this.globalData = (typeof window !== 'undefined' && window.__INITIAL_DATA__) ? window.__INITIAL_DATA__ : {};
        }

        // If the query string contains the word "adminMode" (case-insensitive),
        // set a test bearer token so admin UI appears for local/dev testing.
        try {
            if (typeof window !== 'undefined' && window.location && window.location.search) {
                if (window.location.search.toLowerCase().includes('adminmode')) {
                    this.bearerToken = 'test token';
                }
            }
        } catch (e) {
            // ignore issues reading location in exotic environments
        }
    }
    static getGlobalData() {
        return this.globalData;
    }
    static getFromGlobalData(key) {
        return this.globalData[key];
    }

    static storeToGlobalData(data, key) {
        this.globalData[key] = data[key];
    }

    static setBearerToken(token) {
        this.bearerToken = token;
    }

    static hasBearerToken() {
        return !!this.bearerToken;
    }

    static getBearerToken() {
        return this.bearerToken;
    }
}