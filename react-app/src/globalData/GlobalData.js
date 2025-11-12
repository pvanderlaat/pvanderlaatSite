export default class GlobalData {
    static globalData;
    static initializeGlobalData() {
        if (!this.globalData) {
            this.globalData = window.__INITIAL_DATA__ ?? {};
        }
    }
    static getGlobalData() {
        return this.globalData;
    }
    static getFromGlobalData(key) {
        return this.globalData[key];
    }

    static storeToGlobalData(data, key) {
        if (!(key in this.globalData)) {
            this.globalData[key] = data[key];
        }
    }
}