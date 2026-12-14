import React from 'react';
import { render, act } from '@testing-library/react';
import { MemoryRouter, Routes, Route, useNavigate } from 'react-router-dom';
import { ScrollToTop } from './ScrollToTop';

let go: ReturnType<typeof useNavigate>;
const Capture = () => { go = useNavigate(); return null; };

function renderAt(path: string) {
    return render(
        <MemoryRouter initialEntries={[path]}>
            <ScrollToTop />
            <Capture />
            <Routes><Route path="*" element={<div />} /></Routes>
        </MemoryRouter>);
}

beforeEach(() => {
    window.scrollTo = jest.fn();
});

test('scrolls to the top when a link opens another page', () => {
    renderAt('/projects');
    (window.scrollTo as jest.Mock).mockClear();
    act(() => go('/projects/10'));
    expect(window.scrollTo).toHaveBeenCalledWith(0, 0);
});

test('leaves the scroll alone for query-only changes, such as the projects filter', () => {
    renderAt('/projects');
    (window.scrollTo as jest.Mock).mockClear();
    act(() => go('/projects?category=Web'));
    expect(window.scrollTo).not.toHaveBeenCalled();
});

test('leaves browser back and forward to the browser', () => {
    renderAt('/projects');
    act(() => go('/projects/10'));
    (window.scrollTo as jest.Mock).mockClear();
    act(() => go(-1));
    expect(window.scrollTo).not.toHaveBeenCalled();
});
