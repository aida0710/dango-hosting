export function formatPlaytime(seconds: number): string {
    const hours = Math.floor(seconds / 3600);
    const minutes = Math.floor((seconds % 3600) / 60);
    if (hours > 0) return `${hours}時間${minutes}分`;
    return `${minutes}分`;
}

export function formatItemName(id: string): string {
    return id.replace("minecraft:", "").replaceAll("_", " ");
}

export function formatDate(dateStr: string | null | undefined): string {
    if (!dateStr) return "—";
    try {
        return new Date(dateStr).toLocaleString("ja-JP");
    } catch {
        return dateStr;
    }
}
