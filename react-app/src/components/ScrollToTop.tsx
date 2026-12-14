import { useLayoutEffect } from 'react';
import { useLocation, useNavigationType } from 'react-router-dom';

/**
 * Starts each newly opened page at the top. React Router keeps the window's scroll position
 * across routes, so a project opened from far down the projects grid used to open scrolled
 * down, with its back button and title off screen. Browser back and forward (POP) are left to
 * the browser. Query-only changes, such as the projects filter, don't scroll.
 * Render once, inside the router, before PageTracker.
 */
export const ScrollToTop = () => {
    const { pathname } = useLocation();
    const navigationType = useNavigationType();
    useLayoutEffect(() => {
        if (navigationType !== 'POP') window.scrollTo(0, 0);
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [pathname]);
    return null;
};
