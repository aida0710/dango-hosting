import {Badge} from "@/components/ui/badge";
import type {ServerStatus} from "@/types/api";

const statusConfig: Record<
    ServerStatus,
    { label: string; variant: "default" | "secondary" | "destructive" | "outline" }
> = {
    RUNNING: {label: "稼働中", variant: "default"},
    STOPPED: {label: "停止", variant: "secondary"},
    CREATING: {label: "作成中", variant: "outline"},
    FAILED: {label: "エラー", variant: "destructive"},
};

export function ServerStatusBadge({status}: { status: ServerStatus }) {
    const config = statusConfig[status];
    return <Badge variant={config.variant}>{config.label}</Badge>;
}
