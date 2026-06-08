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
const MAX_SIZE = 420;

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

    // Center circle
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
        const update = () => setSize(Math.min(MAX_SIZE, window.innerWidth - 32));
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
            <h1 className="text-3xl font-bold text-white mb-8 tracking-wide">Spin the Wheel</h1>

            <div className="flex flex-col lg:flex-row items-center lg:items-start gap-6 w-full max-w-2xl justify-center">
                {/* Wheel */}
                <div className="relative flex-shrink-0" style={{ width: size, height: size }}>
                    {/* Pointer */}
                    <div
                        className="absolute z-10"
                        style={{
                            top: -pointerH * 0.33,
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
                    <canvas ref={canvasRef} width={size} height={size} className="rounded-full" />
                </div>

                {/* Legend */}
                <div className="bg-gray-800 border border-gray-700 rounded-xl p-4 shadow-lg w-full lg:w-auto">
                    <p className="text-gray-400 text-xs font-semibold uppercase tracking-widest mb-3">Legend</p>
                    <ul className="space-y-2">
                        {SLICES.map((slice) => (
                            <li key={slice.label} className="flex items-center gap-2 text-sm text-gray-200">
                                <span
                                    className="inline-block w-4 h-4 rounded-sm flex-shrink-0"
                                    style={{ backgroundColor: slice.color }}
                                />
                                <span className="font-bold text-gray-400">{slice.label}</span>
                                <span>{slice.topic}</span>
                            </li>
                        ))}
                    </ul>
                </div>
            </div>

            <button
                onClick={spin}
                disabled={spinning}
                className={`mt-10 px-10 py-4 text-lg font-bold rounded-full transition-all duration-200 shadow-lg
                    ${spinning
                        ? 'bg-gray-600 text-gray-400 cursor-not-allowed'
                        : 'bg-indigo-600 hover:bg-indigo-500 active:scale-95 text-white cursor-pointer'
                    }`}
            >
                {spinning ? 'Spinning…' : 'Spin!'}
            </button>

            {winner !== null && !spinning && (
                <div className="mt-6 text-2xl font-semibold text-white text-center px-4">
                    Landed on{' '}
                    <span
                        className="px-3 py-1 rounded-lg font-bold"
                        style={{ backgroundColor: SLICES[winner].color }}
                    >
                        {SLICES[winner].topic}
                    </span>
                </div>
            )}
        </div>
    );
};
