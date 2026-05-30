import React, { useState, useEffect } from 'react';
import { getCachedImageUrl, lookupCachedImageUrl } from '../callApi/ImageCache';

interface CachedImageProps extends React.ImgHTMLAttributes<HTMLImageElement> {
    src: string;
}

export const CachedImage = ({ src, alt, ...props }: CachedImageProps) => {
    const [resolvedSrc, setResolvedSrc] = useState<string | null>(() => lookupCachedImageUrl(src));

    useEffect(() => {
        const cached = lookupCachedImageUrl(src);
        if (cached) {
            setResolvedSrc(cached);
            return;
        }
        setResolvedSrc(null);
        let active = true;
        getCachedImageUrl(src)
            .then(url => { if (active) setResolvedSrc(url); })
            .catch(() => { if (active) setResolvedSrc(src); });
        return () => { active = false; };
    }, [src]);

    if (!resolvedSrc) return null;
    return <img src={resolvedSrc} alt={alt} {...props} />;
};
