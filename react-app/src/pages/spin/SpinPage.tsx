import { useRef, useState, useEffect, useCallback } from 'react';

const SLICES = [
    { label: '1', color: '#e74c3c', topic: 'Civil Procedure' },
    { label: '2', color: '#e67e22', topic: 'Constitutional Law' },
    { label: '3', color: '#f1c40f', topic: 'Contracts' },
    { label: '4', color: '#2ecc71', topic: 'Criminal Law and Procedure' },
    { label: '5', color: '#1abc9c', topic: 'Evidence' },
    { label: '6', color: '#3498db', topic: 'Real Property' },
    { label: '7', color: '#9b59b6', topic: 'Torts' },
];

const NUM_SLICES = SLICES.length;
const SLICE_ANGLE = (2 * Math.PI) / NUM_SLICES;
const FRICTION = 0.985;
const MIN_SPEED = 0.001;
const MAX_SIZE = 300;

function drawWheel(ctx: CanvasRenderingContext2D, rotation: number, size: number) {
    const cx = size / 2;
    const cy = size / 2;
    const radius = size / 2 - 8;

    for (let i = 0; i < NUM_SLICES; i++) {
        const startAngle = rotation + i * SLICE_ANGLE;
        const endAngle = startAngle + SLICE_ANGLE;

        ctx.beginPath();
        ctx.moveTo(cx, cy);
        ctx.arc(cx, cy, radius, startAngle, endAngle);
        ctx.closePath();
        ctx.fillStyle = SLICES[i].color;
        ctx.fill();
        ctx.strokeStyle = '#1a1a2e';
        ctx.lineWidth = 2;
        ctx.stroke();

        ctx.save();
        ctx.translate(cx, cy);
        ctx.rotate(startAngle + SLICE_ANGLE / 2);
        ctx.textAlign = 'right';
        ctx.fillStyle = '#fff';
        ctx.font = `bold ${size / 12}px sans-serif`;
        ctx.shadowColor = 'rgba(0,0,0,0.5)';
        ctx.shadowBlur = 4;
        ctx.fillText(SLICES[i].label, radius - 16, size / 28);
        ctx.restore();
    }

    ctx.beginPath();
    ctx.arc(cx, cy, size / 14, 0, 2 * Math.PI);
    ctx.fillStyle = '#1a1a2e';
    ctx.fill();
    ctx.strokeStyle = '#fff';
    ctx.lineWidth = 3;
    ctx.stroke();
}

function getWinner(rotation: number): number {
    const normalized = ((-rotation - Math.PI / 2) % (2 * Math.PI) + 2 * Math.PI) % (2 * Math.PI);
    return Math.floor(normalized / SLICE_ANGLE) % NUM_SLICES;
}

export const SpinPage = () => {
    const canvasRef = useRef<HTMLCanvasElement>(null);
    const rotationRef = useRef(0);
    const velocityRef = useRef(0);
    const animFrameRef = useRef<number | null>(null);
    const [spinning, setSpinning] = useState(false);
    const [winner, setWinner] = useState<number | null>(null);
    const [size, setSize] = useState(MAX_SIZE);

    useEffect(() => {
        const update = () => {
            const w = window.innerWidth;
            const h = window.innerHeight;
            const byWidth = w - 32;
            // Reserve ~240px for: navbar, title, legend strip, button, result.
            const byHeight = h - 240;
            setSize(Math.min(MAX_SIZE, byWidth, Math.max(120, byHeight)));
        };
        update();
        window.addEventListener('resize', update);
        return () => window.removeEventListener('resize', update);
    }, []);

    const draw = useCallback(() => {
        const canvas = canvasRef.current;
        if (!canvas) return;
        const ctx = canvas.getContext('2d');
        if (!ctx) return;
        ctx.clearRect(0, 0, size, size);
        drawWheel(ctx, rotationRef.current, size);
    }, [size]);

    useEffect(() => {
        draw();
    }, [draw]);

    const animate = useCallback(() => {
        velocityRef.current *= FRICTION;
        rotationRef.current += velocityRef.current;
        draw();
        if (Math.abs(velocityRef.current) > MIN_SPEED) {
            animFrameRef.current = requestAnimationFrame(animate);
        } else {
            velocityRef.current = 0;
            setSpinning(false);
            setWinner(getWinner(rotationRef.current));
        }
    }, [draw]);

    const spin = () => {
        if (spinning) return;
        setWinner(null);
        setSpinning(true);
        velocityRef.current = 0.25 + Math.random() * 0.3;
        animFrameRef.current = requestAnimationFrame(animate);
    };

    useEffect(() => {
        return () => {
            if (animFrameRef.current !== null) cancelAnimationFrame(animFrameRef.current);
        };
    }, []);

    const scale = size / MAX_SIZE;
    const pointerW = Math.round(14 * scale);
    const pointerH = Math.round(30 * scale);

    return (
        <div className="flex flex-col items-center justify-center min-h-screen bg-gray-900 pt-16 px-4">
            <h1 className="text-2xl sm:text-3xl font-bold text-white mb-3 sm:mb-4 tracking-wide">
                Spin the Wheel
            </h1>

            {/* Legend strip — wraps naturally on small screens */}
            <div className="flex flex-wrap justify-center gap-x-3 sm:gap-x-5 gap-y-1 mb-4 sm:mb-6 max-w-lg">
                {SLICES.map((slice) => (
                    <div key={slice.label} className="flex items-center gap-1 text-xs sm:text-sm text-gray-300">
                        <span
                            className="inline-block w-2.5 h-2.5 sm:w-3 sm:h-3 rounded-sm flex-shrink-0"
                            style={{ backgroundColor: slice.color }}
                        />
                        <span className="font-bold text-gray-400">{slice.label}</span>
                        <span>{slice.topic}</span>
                    </div>
                ))}
            </div>

            {/* Wheel */}
            <div className="relative flex-shrink-0" style={{ width: size, height: size + pointerH }}>
                <div
                    className="absolute z-10"
                    style={{
                        top: 0,
                        left: '50%',
                        transform: 'translateX(-50%)',
                        width: 0,
                        height: 0,
                        borderLeft: `${pointerW}px solid transparent`,
                        borderRight: `${pointerW}px solid transparent`,
                        borderTop: `${pointerH}px solid #fff`,
                        filter: 'drop-shadow(0 2px 4px rgba(0,0,0,0.5))',
                    }}
                />
                <canvas
                    ref={canvasRef}
                    width={size}
                    height={size}
                    className="rounded-full absolute"
                    style={{ top: pointerH }}
                />
            </div>

            <button
                onClick={spin}
                disabled={spinning}
                className={`mt-4 sm:mt-8 px-8 sm:px-10 py-3 sm:py-4 text-base sm:text-lg font-bold rounded-full transition-all duration-200 shadow-lg
                    ${spinning
                        ? 'bg-gray-600 text-gray-400 cursor-not-allowed'
                        : 'bg-indigo-600 hover:bg-indigo-500 active:scale-95 text-white cursor-pointer'
                    }`}
            >
                {spinning ? 'Spinning…' : 'Spin!'}
            </button>

            {winner !== null && !spinning && (
                <div className="mt-3 sm:mt-5 text-lg sm:text-2xl font-semibold text-white text-center px-4">
                    Landed on{' '}
                    <span
                        className="px-2 sm:px-3 py-1 rounded-lg font-bold"
                        style={{ backgroundColor: SLICES[winner].color }}
                    >
                        {SLICES[winner].topic}
                    </span>
                </div>
            )}
        </div>
    );
};
