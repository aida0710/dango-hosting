import {useState} from "react";
import {Link, useNavigate} from "react-router";
import {Card, CardContent} from "@/components/ui/card";
import {Button} from "@/components/ui/button";
import {Input} from "@/components/ui/input";
import {PageHeader} from "@/components/PageHeader";
import {Search, UserCircle} from "lucide-react";
import {useQuery} from "@tanstack/react-query";
import {fetchLeaderboard} from "@/api/client";

export function PlayerSearch() {
    const [query, setQuery] = useState("");
    const navigate = useNavigate();

    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        const q = query.trim();
        if (!q) return;
        navigate(`/user/${encodeURIComponent(q)}`);
    };

    // ランキングからプレイヤー一覧を取得して候補として表示
    const {data: minerData} = useQuery({
        queryKey: ["leaderboard", "miner"],
        queryFn: () => fetchLeaderboard("miner"),
    });

    const knownPlayers = minerData?.entries ?? [];

    // 入力中のフィルタリング
    const filtered = query.trim()
        ? knownPlayers.filter((p) =>
            p.playerName.toLowerCase().includes(query.trim().toLowerCase())
        )
        : [];

    return (
        <div className="space-y-6">
            <PageHeader icon={Search} title="プレイヤー検索" description="プレイヤー名で検索してプロフィールを閲覧"/>

            <div className="dango-fade-in dango-stagger-1">
                <Card>
                    <CardContent className="pt-6">
                        <form onSubmit={handleSubmit} className="flex gap-2">
                            <Input
                                type="text"
                                value={query}
                                onChange={(e) => setQuery(e.target.value)}
                                placeholder="プレイヤー名を入力..."
                                autoFocus
                                className="flex-1"
                            />
                            <Button type="submit" disabled={!query.trim()}>
                                検索
                            </Button>
                        </form>
                    </CardContent>
                </Card>
            </div>

            {/* 入力中のサジェスト */}
            {filtered.length > 0 && (
                <div className="dango-fade-in space-y-2">
                    <p className="text-sm text-muted-foreground">候補</p>
                    <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
                        {filtered.map((player) => (
                            <Link key={player.playerUuid} to={`/user/${player.playerName}`}>
                                <Card className="dango-card-hover">
                                    <CardContent className="flex items-center gap-3 py-3 px-4">
                                        <UserCircle className="h-5 w-5 text-muted-foreground"/>
                                        <span className="text-sm font-medium">{player.playerName}</span>
                                    </CardContent>
                                </Card>
                            </Link>
                        ))}
                    </div>
                </div>
            )}

            {/* ランキングに載っているプレイヤー一覧 */}
            {!query.trim() && knownPlayers.length > 0 && (
                <div className="dango-fade-in dango-stagger-2 space-y-3">
                    <h3 className="text-lg font-semibold dango-section-title">アクティブプレイヤー</h3>
                    <div className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
                        {knownPlayers.map((player) => (
                            <Link key={player.playerUuid} to={`/user/${player.playerName}`}>
                                <Card className="dango-card-hover">
                                    <CardContent className="flex items-center gap-3 py-3 px-4">
                                        <UserCircle className="h-5 w-5 text-muted-foreground"/>
                                        <span className="text-sm font-medium">{player.playerName}</span>
                                        <span className="ml-auto text-xs text-muted-foreground">
                                            Lv.{player.level}
                                        </span>
                                    </CardContent>
                                </Card>
                            </Link>
                        ))}
                    </div>
                </div>
            )}
        </div>
    );
}
