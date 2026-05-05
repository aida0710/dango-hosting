import {useQuery} from "@tanstack/react-query";
import {fetchServers} from "@/api/client";
import {ServerCard} from "@/components/ServerCard";
import {RefreshButton} from "@/components/RefreshButton";
import {PageHeader} from "@/components/PageHeader";
import {CardSkeleton} from "@/components/Skeleton";
import {Server, ServerOff, Users} from "lucide-react";

const STATIC_SERVERS = ["lobby", "master"];

export function ServerList() {
    const {data, isPending, isError, error, isFetching, refetch} = useQuery({
        queryKey: ["servers"],
        queryFn: fetchServers,
    });

    if (isPending)
        return (
            <div className="space-y-6">
                <PageHeader icon={Server} title="サーバー一覧"/>
                <CardSkeleton count={6}/>
            </div>
        );

    if (isError)
        return <div className="text-destructive">{error.message}</div>;

    const dynamicServers = data.servers.filter(
        (s) => !STATIC_SERVERS.includes(s.name)
    );

    return (
        <div className="space-y-6">
            <PageHeader icon={Server} title="サーバー一覧">
                <div className="flex items-center gap-3">
                    <div className="flex items-center gap-1.5 text-sm text-muted-foreground">
                        <Users className="h-4 w-4"/>
                        <span>全体 <strong className="text-foreground">{data.totalPlayers}</strong> 人</span>
                    </div>
                    <RefreshButton onClick={() => refetch()} isFetching={isFetching}/>
                </div>
            </PageHeader>

            {dynamicServers.length === 0 ? (
                <div className="dango-fade-in flex flex-col items-center gap-3 py-12 text-muted-foreground">
                    <ServerOff className="h-12 w-12 opacity-40"/>
                    <p>サーバーがありません</p>
                </div>
            ) : (
                <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                    {dynamicServers.map((server, i) => (
                        <div key={server.name} className={`dango-fade-in dango-stagger-${Math.min(i + 1, 5)}`}>
                            <ServerCard server={server}/>
                        </div>
                    ))}
                </div>
            )}
        </div>
    );
}
