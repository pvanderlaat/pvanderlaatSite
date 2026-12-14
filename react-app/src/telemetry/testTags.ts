/** For page tests: "name" or "name#id" for every data-log element on the page, in DOM order. */
export function dataLogTags(): string[] {
    // eslint-disable-next-line testing-library/no-node-access
    return Array.from(document.querySelectorAll('[data-log]')).map(el => {
        const id = el.getAttribute('data-log-id');
        return id ? `${el.getAttribute('data-log')}#${id}` : (el.getAttribute('data-log') ?? '');
    });
}

/** For page tests: the data-log names of an element's tracked ancestors, outermost first. */
export function trackedParents(el: Element): string[] {
    const names: string[] = [];
    // eslint-disable-next-line testing-library/no-node-access
    let p = el.parentElement?.closest('[data-log]');
    while (p) {
        names.unshift(p.getAttribute('data-log') ?? '');
        // eslint-disable-next-line testing-library/no-node-access
        p = p.parentElement?.closest('[data-log]');
    }
    return names;
}
