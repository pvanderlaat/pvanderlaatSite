import { render } from '@testing-library/react';
import { LoadingMask } from './LoadingMask';

test('renders the loading spinner', () => {
    const { container } = render(<LoadingMask />);
    expect(container.querySelector('.animate-spin')).toBeInTheDocument();
});
