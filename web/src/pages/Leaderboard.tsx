import {useQuery} from "@tanstack/react-query";
import {Link, useSearchParams} from "react-router";
import {Tabs, TabsContent, TabsList, TabsTrigger,} from "@/components/ui/tabs";
import {Table, TableBody, TableCell, TableHead, TableHeader, TableRow,} from "@/components/ui/table";
import {Badge} from "@/components/ui/badge";
import {Card} from "@/components/ui/card";
import {fetchLeaderboard} from "@/api/client";
import {formatPlaytime} from "@/lib/format";
import {PageHeader} from "@/components/PageHeader";
import {TableSkeleton} from "@/components/Skeleton";
import {Trophy, Pickaxe, Clock, ShoppingBag, Hammer, Sword} from "lucide-react";

const categories = [
    {key: "miner", label: "採掘師", icon: Pickaxe, formatValue: (v: number) => `${v.toLocaleString()} ブロック`},
    {key: "citizen", label: "市民", icon: Clock, formatValue: (v: number) => formatPlaytime(v)},
    {key: "merchant", label: "商人", icon: ShoppingBag, formatValue: (v: number) => `${v.toLocaleString()} 回`},
    {key: "builder", label: "建築家", icon: Hammer, formatValue: (v: number) => `${v.toLocaleString()} ブロック`},
    {key: "slayer", label: "討伐者", icon: Sword, formatValue: (v: number) => `${v.toLocaleString()} 体`},
] as const;

function LeaderboardTable({
                              category,
                              formatValue,
                          }: {
    category: string;
    formatValue: (v: number) => string;
}) {
    const {data, isPending, isError} = useQuery({
        queryKey: ["leaderboard", category],
        queryFn: () => fetchLeaderboard(category),
    });

    if (isPending)
        return <TableSkeleton rows={5}/>;
    if (isError)
        return <div className="text-destructive py-4">データの取得に失敗しました</div>;

    const entries = data?.entries ?? [];

    if (entries.length === 0) {
        return (
            <div className="text-muted-foreground py-4">
                まだランキングデータがありません
            </div>
        );
    }

    return (
        <Card className="overflow-hidden">
            <Table>
                <TableHeader>
                    <TableRow>
                        <TableHead className="w-12">順位</TableHead>
                        <TableHead>プレイヤー</TableHead>
                        <TableHead className="text-center">レベル</TableHead>
                        <TableHead className="text-right">累計</TableHead>
                    </TableRow>
                </TableHeader>
                <TableBody>
                    {entries.map((entry, i) => (
                        <TableRow
                            key={entry.playerUuid}
                            className={i < 3 ? "bg-primary/[0.04]" : ""}
                        >
                            <TableCell className="font-medium">
                                {i === 0 ? "\uD83E\uDD47" : i === 1 ? "\uD83E\uDD48" : i === 2 ? "\uD83E\uDD49" : `${i + 1}`}
                            </TableCell>
                            <TableCell>
                                <Link to={`/user/${entry.playerName}`} className="hover:underline text-primary">
                                    {entry.playerName}
                                </Link>
                            </TableCell>
                            <TableCell className="text-center">
                                <Badge variant="secondary">Lv.{entry.level}</Badge>
                            </TableCell>
                            <TableCell className="text-right tabular-nums">
                                {formatValue(entry.value)}
                            </TableCell>
                        </TableRow>
                    ))}
                </TableBody>
            </Table>
        </Card>
    );
}

export function Leaderboard() {
    const [searchParams, setSearchParams] = useSearchParams();
    const activeTab = searchParams.get("tab") ?? "miner";

    const handleTabChange = (value: string) => {
        setSearchParams({tab: value});
    };

    return (
        <div className="space-y-6">
            <PageHeader icon={Trophy} title="リーダーボード" description="各カテゴリのトップ10"/>

            <div className="dango-fade-in dango-stagger-1">
                <Tabs value={activeTab} onValueChange={handleTabChange}>
                    <TabsList className="grid w-full grid-cols-5">
                        {categories.map(({key, label, icon: Icon}) => (
                            <TabsTrigger key={key} value={key} className="flex items-center gap-1.5">
                                <Icon className="h-3.5 w-3.5"/>
                                <span className="hidden sm:inline">{label}</span>
                            </TabsTrigger>
                        ))}
                    </TabsList>
                    {categories.map(({key, formatValue}) => (
                        <TabsContent key={key} value={key}>
                            <LeaderboardTable category={key} formatValue={formatValue}/>
                        </TabsContent>
                    ))}
                </Tabs>
            </div>
        </div>
    );
}
