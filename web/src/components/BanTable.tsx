import {Table, TableBody, TableCell, TableHead, TableHeader, TableRow,} from "@/components/ui/table";
import type {NetworkBanResponse, ServerBanResponse} from "@/types/api";

function formatDate(dateStr: string): string {
    try {
        return new Date(dateStr).toLocaleString("ja-JP");
    } catch {
        return dateStr;
    }
}

export function NetworkBanTable({bans}: { bans: NetworkBanResponse[] }) {
    if (bans.length === 0) {
        return <p className="text-sm text-muted-foreground">BANされているプレイヤーはいません</p>;
    }

    return (
        <Table>
            <TableHeader>
                <TableRow>
                    <TableHead>プレイヤー</TableHead>
                    <TableHead>理由</TableHead>
                    <TableHead>BAN実行者</TableHead>
                    <TableHead>日時</TableHead>
                    <TableHead>有効期限</TableHead>
                </TableRow>
            </TableHeader>
            <TableBody>
                {bans.map((ban) => (
                    <TableRow key={ban.id}>
                        <TableCell className="font-medium">{ban.playerName}</TableCell>
                        <TableCell>{ban.reason}</TableCell>
                        <TableCell className="text-muted-foreground">{ban.bannedByName ?? ban.bannedBy}</TableCell>
                        <TableCell
                            className="text-muted-foreground tabular-nums">{formatDate(ban.createdAt)}</TableCell>
                        <TableCell className="text-muted-foreground tabular-nums">
                            {ban.expiresAt ? formatDate(ban.expiresAt) : "永久"}
                        </TableCell>
                    </TableRow>
                ))}
            </TableBody>
        </Table>
    );
}

export function ServerBanTable({bans}: { bans: ServerBanResponse[] }) {
    if (bans.length === 0) {
        return <p className="text-sm text-muted-foreground">BANされているプレイヤーはいません</p>;
    }

    return (
        <Table>
            <TableHeader>
                <TableRow>
                    <TableHead>プレイヤー</TableHead>
                    <TableHead>理由</TableHead>
                    <TableHead>BAN実行者</TableHead>
                    <TableHead>日時</TableHead>
                </TableRow>
            </TableHeader>
            <TableBody>
                {bans.map((ban) => (
                    <TableRow key={ban.id}>
                        <TableCell className="font-medium">{ban.playerName}</TableCell>
                        <TableCell>{ban.reason}</TableCell>
                        <TableCell className="text-muted-foreground">{ban.bannedBy}</TableCell>
                        <TableCell
                            className="text-muted-foreground tabular-nums">{formatDate(ban.createdAt)}</TableCell>
                    </TableRow>
                ))}
            </TableBody>
        </Table>
    );
}
