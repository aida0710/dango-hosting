import {Card} from "@/components/ui/card";
import {Separator} from "@/components/ui/separator";
import {Table, TableBody, TableCell, TableHead, TableHeader, TableRow} from "@/components/ui/table";
import {formatItemName, formatPlaytime} from "@/lib/format";
import type {PlayerStatsResponse} from "@/types/api";

export function StatsSection({stats}: { stats: PlayerStatsResponse }) {
    const topBlocks = Object.entries(stats.blocks ?? {})
        .sort(([, a], [, b]) => b - a)
        .slice(0, 5);

    const topMobKills = Object.entries(stats.mobKills ?? {})
        .sort(([, a], [, b]) => b - a)
        .slice(0, 5);

    const topBlockPlaces = Object.entries(stats.blockPlaces ?? {})
        .sort(([, a], [, b]) => b - a)
        .slice(0, 5);

    return (
        <>
            <section className="grid gap-6 lg:grid-cols-3">
                {topBlocks.length > 0 && (
                    <Card className="p-4 space-y-2">
                        <h3 className="text-lg font-semibold dango-section-title">採掘 TOP5</h3>
                        <Table>
                            <TableHeader>
                                <TableRow>
                                    <TableHead>ブロック</TableHead>
                                    <TableHead className="text-right">数</TableHead>
                                </TableRow>
                            </TableHeader>
                            <TableBody>
                                {topBlocks.map(([id, count]) => (
                                    <TableRow key={id}>
                                        <TableCell>{formatItemName(id)}</TableCell>
                                        <TableCell className="text-right tabular-nums">
                                            {count.toLocaleString()}
                                        </TableCell>
                                    </TableRow>
                                ))}
                            </TableBody>
                        </Table>
                    </Card>
                )}

                {topMobKills.length > 0 && (
                    <Card className="p-4 space-y-2">
                        <h3 className="text-lg font-semibold dango-section-title">討伐 TOP5</h3>
                        <Table>
                            <TableHeader>
                                <TableRow>
                                    <TableHead>Mob</TableHead>
                                    <TableHead className="text-right">数</TableHead>
                                </TableRow>
                            </TableHeader>
                            <TableBody>
                                {topMobKills.map(([id, count]) => (
                                    <TableRow key={id}>
                                        <TableCell>{formatItemName(id)}</TableCell>
                                        <TableCell className="text-right tabular-nums">
                                            {count.toLocaleString()}
                                        </TableCell>
                                    </TableRow>
                                ))}
                            </TableBody>
                        </Table>
                    </Card>
                )}

                {topBlockPlaces.length > 0 && (
                    <Card className="p-4 space-y-2">
                        <h3 className="text-lg font-semibold dango-section-title">設置 TOP5</h3>
                        <Table>
                            <TableHeader>
                                <TableRow>
                                    <TableHead>ブロック</TableHead>
                                    <TableHead className="text-right">数</TableHead>
                                </TableRow>
                            </TableHeader>
                            <TableBody>
                                {topBlockPlaces.map(([id, count]) => (
                                    <TableRow key={id}>
                                        <TableCell>{formatItemName(id)}</TableCell>
                                        <TableCell className="text-right tabular-nums">
                                            {count.toLocaleString()}
                                        </TableCell>
                                    </TableRow>
                                ))}
                            </TableBody>
                        </Table>
                    </Card>
                )}
            </section>

            {Object.keys(stats.playtimeByServer).length > 0 && (
                <>
                    <Separator/>
                    <section className="space-y-2">
                        <h3 className="text-lg font-semibold dango-section-title">サーバー別プレイ時間</h3>
                        <Table>
                            <TableHeader>
                                <TableRow>
                                    <TableHead>サーバー</TableHead>
                                    <TableHead className="text-right">プレイ時間</TableHead>
                                </TableRow>
                            </TableHeader>
                            <TableBody>
                                {Object.entries(stats.playtimeByServer ?? {})
                                    .sort(([, a], [, b]) => b - a)
                                    .map(([server, seconds]) => (
                                        <TableRow key={server}>
                                            <TableCell>{server}</TableCell>
                                            <TableCell className="text-right tabular-nums">
                                                {formatPlaytime(seconds)}
                                            </TableCell>
                                        </TableRow>
                                    ))}
                            </TableBody>
                        </Table>
                    </section>
                </>
            )}
        </>
    );
}
