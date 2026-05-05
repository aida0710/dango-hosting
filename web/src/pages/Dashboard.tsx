import {useQuery} from "@tanstack/react-query";
import {Card, CardDescription, CardHeader, CardTitle,} from "@/components/ui/card";
import {Badge} from "@/components/ui/badge";
import {fetchServers, fetchStaticServers} from "@/api/client";
import {RefreshButton} from "@/components/RefreshButton";
import {PageHeader} from "@/components/PageHeader";
import {CardSkeleton} from "@/components/Skeleton";
import {LayoutDashboard, Users} from "lucide-react";

export function Dashboard() {
    const serversQuery = useQuery({
        queryKey: ["servers"],
        queryFn: fetchServers,
    });

    const staticQuery = useQuery({
        queryKey: ["static-servers"],
        queryFn: fetchStaticServers,
    });

    const isFetching = serversQuery.isFetching || staticQuery.isFetching;
    const refetchAll = () => {
        serversQuery.refetch();
        staticQuery.refetch();
    };

    const isPending = serversQuery.isPending || staticQuery.isPending;

    if (isPending)
        return (
            <div className="space-y-6">
                <PageHeader icon={LayoutDashboard} title="ダッシュボード"/>
                <CardSkeleton count={2}/>
                <CardSkeleton count={3}/>
            </div>
        );

    if (serversQuery.isError)
        return (
            <div className="text-destructive">
                {serversQuery.error.message}
            </div>
        );

    const dynamicServers = serversQuery.data?.servers ?? [];
    const staticServers = staticQuery.data?.servers ?? [];
    const runningCount = dynamicServers.filter(
        (s) => s.status === "RUNNING"
    ).length;
    const staticOnline = staticServers.reduce((sum, s) => sum + (s.onlinePlayers ?? 0), 0);
    const dynamicOnline = dynamicServers.reduce((sum, s) => sum + s.playerCount, 0);
    const totalOnline = staticOnline + dynamicOnline;

    return (
        <div className="space-y-6">
            <PageHeader icon={LayoutDashboard} title="ダッシュボード">
                <div className="flex items-center gap-3">
                    <div className="flex items-center gap-1.5 text-sm text-muted-foreground">
                        <Users className="h-4 w-4"/>
                        <span>サーバー内合計オンライン数 <strong className="text-foreground">{totalOnline}</strong> 人</span>
                    </div>
                    <RefreshButton onClick={refetchAll} isFetching={isFetching}/>
                </div>
            </PageHeader>

            {/* 静的サーバー */}
            <section className="space-y-3 dango-fade-in dango-stagger-1">
                <h3 className="text-lg font-semibold dango-section-title">常設サーバー</h3>
                <div className="grid gap-4 sm:grid-cols-2">
                    {staticServers.map((server) => (
                        <Card key={server.name} className="dango-card-hover">
                            <CardHeader className="pb-2">
                                <div className="flex items-center justify-between">
                                    <CardTitle className="text-base">{server.name}</CardTitle>
                                    <div className="flex items-center gap-2">
                                        {server.online === true && (
                                            <Badge className="bg-primary text-primary-foreground">オンライン</Badge>
                                        )}
                                        {server.online === false && (
                                            <Badge variant="destructive">オフライン</Badge>
                                        )}
                                        {server.online == null && (
                                            <Badge variant="secondary">確認中</Badge>
                                        )}
                                        <Badge variant="outline">{server.serverType}</Badge>
                                    </div>
                                </div>
                                <CardDescription>
                                    {server.online === true
                                        ? `${server.onlinePlayers} / ${server.maxPlayers} プレイヤー`
                                        : `ポート ${server.port}`}
                                </CardDescription>
                            </CardHeader>
                        </Card>
                    ))}
                    {staticServers.length === 0 && (
                        <p className="text-sm text-muted-foreground">常設サーバーなし</p>
                    )}
                </div>
            </section>

            {/* 動的サーバーサマリー */}
            <section className="space-y-3 dango-fade-in dango-stagger-2">
                <h3 className="text-lg font-semibold dango-section-title">プレイヤーサーバー</h3>
                <div className="grid gap-4 sm:grid-cols-4">
                    <Card className="border-t-3 border-t-emerald-400/60">
                        <CardHeader className="pb-2">
                            <CardDescription>オンライン</CardDescription>
                            <CardTitle className="text-3xl tabular-nums">{dynamicOnline}人</CardTitle>
                        </CardHeader>
                    </Card>
                    <Card className="border-t-3 border-t-primary/60">
                        <CardHeader className="pb-2">
                            <CardDescription>稼働中</CardDescription>
                            <CardTitle className="text-3xl tabular-nums">{runningCount}</CardTitle>
                        </CardHeader>
                    </Card>
                    <Card className="border-t-3 border-t-orange-400/60">
                        <CardHeader className="pb-2">
                            <CardDescription>停止中</CardDescription>
                            <CardTitle className="text-3xl tabular-nums">
                                {dynamicServers.filter((s) => s.status === "STOPPED").length}
                            </CardTitle>
                        </CardHeader>
                    </Card>
                    <Card className="border-t-3 border-t-sky-400/60">
                        <CardHeader className="pb-2">
                            <CardDescription>合計</CardDescription>
                            <CardTitle className="text-3xl tabular-nums">
                                {dynamicServers.length}
                            </CardTitle>
                        </CardHeader>
                    </Card>
                </div>
            </section>
        </div>
    );
}
