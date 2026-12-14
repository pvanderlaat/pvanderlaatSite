import { useEffect } from 'react';
import { useLocation } from 'react-router-dom';
import { trackPageview } from './track';

/** Sends a page view on every route change. Render once, inside the router. */
export const PageTracker = () => {
    const location = useLocation();
    useEffect(() => {
        trackPageview(location.pathname, location.key);
    }, [location.pathname, location.key]);
    return null;
};
