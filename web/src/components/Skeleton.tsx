export function CardSkeleton({count = 3}: { count?: number }) {
    return (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {Array.from({length: count}).map((_, i) => (
                <div key={i} className="dango-skeleton h-28 rounded-xl"/>
            ))}
        </div>
    );
}

export function TableSkeleton({rows = 5}: { rows?: number }) {
    return (
        <div className="space-y-2">
            <div className="dango-skeleton h-10 rounded-lg"/>
            {Array.from({length: rows}).map((_, i) => (
                <div key={i} className="dango-skeleton h-12 rounded-lg"/>
            ))}
        </div>
    );
}
