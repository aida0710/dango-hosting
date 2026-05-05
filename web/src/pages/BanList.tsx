import {useQuery} from "@tanstack/react-query";
import {Card, CardContent, CardHeader, CardTitle} from "@/components/ui/card";
import {fetchNetworkBans} from "@/api/client";
import {NetworkBanTable} from "@/components/BanTable";
import {RefreshButton} from "@/components/RefreshButton";
import {PageHeader} from "@/components/PageHeader";
import {TableSkeleton} from "@/components/Skeleton";
import {ShieldAlert} from "lucide-react";

export function BanList() {
    const query = useQuery({
        queryKey: ["network-bans"],
        queryFn: fetchNetworkBans,
    });

    if (query.isPending) {
        return (
            <div className="space-y-6">
                <PageHeader icon={ShieldAlert} title="BANリスト" description="ネットワーク全体のBANされているプレイヤー一覧"/>
                <TableSkeleton rows={5}/>
            </div>
        );
    }
    if (query.isError) {
        return (
            <div className="text-destructive">
                {query.error.message}
            </div>
        );
    }

    return (
        <div className="space-y-6">
            <PageHeader icon={ShieldAlert} title="BANリスト" description="ネットワーク全体のBANされているプレイヤー一覧">
                <RefreshButton onClick={() => query.refetch()} isFetching={query.isFetching}/>
            </PageHeader>

            <div className="dango-fade-in dango-stagger-1">
                <Card className="border-l-4 border-l-destructive/30">
                    <CardHeader>
                        <CardTitle className="text-base">アクティブなBAN ({query.data.bans.length}件)</CardTitle>
                    </CardHeader>
                    <CardContent>
                        <NetworkBanTable bans={query.data.bans}/>
                    </CardContent>
                </Card>
            </div>
        </div>
    );
}
