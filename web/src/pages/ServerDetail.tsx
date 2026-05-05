import {useState} from "react";
import {Link, useParams} from "react-router";
import {useQuery} from "@tanstack/react-query";
import {Card, CardContent, CardHeader, CardTitle} from "@/components/ui/card";
import {Button} from "@/components/ui/button";
import {downloadWorldData, fetchServer, fetchServerBans, fetchServerMembers} from "@/api/client";
import {ServerStatusBadge} from "@/components/ServerStatusBadge";
import {MemberTable} from "@/components/MemberTable";
import {ServerBanTable} from "@/components/BanTable";
import {RefreshButton} from "@/components/RefreshButton";
import {CardSkeleton} from "@/components/Skeleton";
import {accessModeLabels, difficultyLabels, gamemodeLabels, templateLabels} from "@/lib/labels";
import {formatDate} from "@/lib/format";

export function ServerDetail() {
    const {name} = useParams<{ name: string }>();

    const serverQuery = useQuery({
        queryKey: ["server", name],
        queryFn: () => fetchServer(name!),
        enabled: !!name,
    });

    const membersQuery = useQuery({
        queryKey: ["server-members", name],
        queryFn: () => fetchServerMembers(name!),
        enabled: !!name,
    });

    const bansQuery = useQuery({
        queryKey: ["server-bans", name],
        queryFn: () => fetchServerBans(name!),
        enabled: !!name,
    });

    const isFetching = serverQuery.isFetching || membersQuery.isFetching || bansQuery.isFetching;
    const refetchAll = () => {
        serverQuery.refetch();
        membersQuery.refetch();
        bansQuery.refetch();
    };

    if (serverQuery.isPending)
        return (
            <div className="space-y-6">
                <div className="dango-skeleton h-8 w-48 rounded-lg"/>
                <CardSkeleton count={4}/>
            </div>
        );
    if (serverQuery.isError)
        return (
            <div className="text-destructive">
                {serverQuery.error.message}
            </div>
        );

    const server = serverQuery.data;

    return (
        <div className="space-y-6">
            <div className="dango-fade-in flex items-center justify-between">
                <div className="space-y-1">
                    <div className="flex items-center gap-3">
                        <Link
                            to="/servers"
                            className="text-sm text-muted-foreground hover:text-foreground"
                        >
                            サーバー一覧
                        </Link>
                        <span className="text-muted-foreground">/</span>
                        <h2 className="text-2xl font-bold tracking-tight">
                            {server.name}
                        </h2>
                    </div>
                    {server.ownerName && (
                        <p className="text-sm text-muted-foreground">作成者: {server.ownerName}</p>
                    )}
                </div>
                <div className="flex items-center gap-3">
                    <span className="flex items-center gap-1 text-sm text-muted-foreground">
                        <span className="text-red-500">&hearts;</span>
                        {server.likeCount}
                    </span>
                    <ServerStatusBadge status={server.status}/>
                    <RefreshButton onClick={refetchAll} isFetching={isFetching}/>
                </div>
            </div>

            <p className="text-sm text-muted-foreground">
                ゲーム内で <code className="bg-muted px-1 rounded">/dango like</code> でいいねできます
            </p>

            {/* サーバー情報 */}
            <div className="dango-fade-in dango-stagger-1 grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
                <Card className="border-t-3 border-t-primary/60">
                    <CardHeader className="pb-2">
                        <CardTitle className="text-sm font-medium text-muted-foreground">
                            テンプレート
                        </CardTitle>
                    </CardHeader>
                    <CardContent className="text-lg font-semibold">
                        {templateLabels[server.template] ?? server.template}
                    </CardContent>
                </Card>
                <Card className="border-t-3 border-t-orange-400/60">
                    <CardHeader className="pb-2">
                        <CardTitle className="text-sm font-medium text-muted-foreground">
                            ゲームモード
                        </CardTitle>
                    </CardHeader>
                    <CardContent className="text-lg font-semibold">
                        {gamemodeLabels[server.gamemode] ?? server.gamemode}
                    </CardContent>
                </Card>
                <Card className="border-t-3 border-t-red-400/60">
                    <CardHeader className="pb-2">
                        <CardTitle className="text-sm font-medium text-muted-foreground">
                            難易度
                        </CardTitle>
                    </CardHeader>
                    <CardContent className="text-lg font-semibold">
                        {difficultyLabels[server.difficulty] ?? server.difficulty}
                    </CardContent>
                </Card>
                <Card className="border-t-3 border-t-sky-400/60">
                    <CardHeader className="pb-2">
                        <CardTitle className="text-sm font-medium text-muted-foreground">
                            プレイヤー
                        </CardTitle>
                    </CardHeader>
                    <CardContent className="text-lg font-semibold">
                        {server.playerCount} / {server.maxPlayers}
                    </CardContent>
                </Card>
                <Card className="border-t-3 border-t-purple-400/60">
                    <CardHeader className="pb-2">
                        <CardTitle className="text-sm font-medium text-muted-foreground">
                            ポート
                        </CardTitle>
                    </CardHeader>
                    <CardContent className="text-lg font-semibold">
                        {server.port}
                    </CardContent>
                </Card>
            </div>

            {/* アクセス設定 */}
            <section className="space-y-3 dango-fade-in dango-stagger-2">
                <h3 className="text-lg font-semibold dango-section-title">アクセス設定</h3>
                <Card>
                    <CardContent className="pt-6 space-y-2 text-sm">
                        <div className="flex justify-between">
                            <span className="text-muted-foreground">アクセスモード</span>
                            <span>
                {accessModeLabels[server.accessMode] ?? server.accessMode}
              </span>
                        </div>
                        <div className="flex justify-between">
              <span className="text-muted-foreground">
                ゲストゲームモード
              </span>
                            <span>
                {gamemodeLabels[server.guestGamemode] ?? server.guestGamemode}
              </span>
                        </div>
                        <div className="flex justify-between">
                            <span className="text-muted-foreground">作成日時</span>
                            <span>{formatDate(server.createdAt)}</span>
                        </div>
                        <div className="flex justify-between">
                            <span className="text-muted-foreground">最終起動</span>
                            <span>{server.lastActive ? formatDate(server.lastActive) : "—"}</span>
                        </div>
                    </CardContent>
                </Card>
            </section>

            {/* メンバー一覧 */}
            <section className="space-y-3 dango-fade-in dango-stagger-3">
                <h3 className="text-lg font-semibold dango-section-title">メンバー</h3>
                <Card>
                    <CardContent className="pt-6">
                        {membersQuery.isPending ? (
                            <p className="text-sm text-muted-foreground">読み込み中…</p>
                        ) : membersQuery.isError ? (
                            <p className="text-sm text-destructive">
                                メンバー情報の取得に失敗しました
                            </p>
                        ) : (
                            <MemberTable members={membersQuery.data.members}/>
                        )}
                    </CardContent>
                </Card>
            </section>

            {/* BANリスト */}
            <section className="space-y-3 dango-fade-in dango-stagger-4">
                <h3 className="text-lg font-semibold dango-section-title">BANリスト</h3>
                <Card>
                    <CardContent className="pt-6">
                        {bansQuery.isPending ? (
                            <p className="text-sm text-muted-foreground">読み込み中…</p>
                        ) : bansQuery.isError ? (
                            <p className="text-sm text-destructive">BANリストの取得に失敗しました</p>
                        ) : (
                            <ServerBanTable bans={bansQuery.data.bans}/>
                        )}
                    </CardContent>
                </Card>
            </section>

            {/* ワールドデータエクスポート */}
            {localStorage.getItem("token") && (
                <WorldDownloadSection serverName={name!} serverStatus={server.status}/>
            )}
        </div>
    );
}

function WorldDownloadSection({serverName, serverStatus}: { serverName: string; serverStatus: string }) {
    const [downloading, setDownloading] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const isStopped = serverStatus === "STOPPED";

    const handleDownload = async () => {
        setDownloading(true);
        setError(null);
        try {
            await downloadWorldData(serverName);
        } catch (e) {
            setError(e instanceof Error ? e.message : "ダウンロードに失敗しました");
        } finally {
            setDownloading(false);
        }
    };

    return (
        <section className="space-y-3 dango-fade-in dango-stagger-5">
            <h3 className="text-lg font-semibold dango-section-title">ワールドデータ</h3>
            <Card>
                <CardContent className="pt-6 space-y-3">
                    <p className="text-sm text-muted-foreground">
                        ワールドデータをZIPファイルでダウンロードできます。サーバーオーナーのみ、サーバー停止中に利用可能です。
                    </p>
                    <div className="flex items-center gap-3">
                        <Button
                            onClick={handleDownload}
                            disabled={!isStopped || downloading}
                        >
                            {downloading ? "ダウンロード中…" : "ワールドをダウンロード"}
                        </Button>
                        {!isStopped && (
                            <span className="text-sm text-muted-foreground">
                サーバーを停止してからエクスポートしてください
              </span>
                        )}
                    </div>
                    {error && (
                        <p className="text-sm text-destructive">{error}</p>
                    )}
                </CardContent>
            </Card>
        </section>
    );
}
