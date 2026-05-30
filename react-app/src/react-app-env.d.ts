/// <reference types="react-scripts" />

declare module '*.css' {
    const styles: Record<string, string>;
    export default styles;
}

interface Window {
    __INITIAL_DATA__?: Record<string, any>;
}
