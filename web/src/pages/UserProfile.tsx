import {useParams} from "react-router";
import {useQuery} from "@tanstack/react-query";
import {Card, CardDescription, CardHeader, CardTitle} from "@/components/ui/card";
import {fetchPlayerProfile} from "@/api/client";
import {formatPlaytime} from "@/lib/format";
import {LevelsSection} from "@/components/profile/LevelsSection";
import {MilestonesSection} from "@/components/profile/MilestonesSection";
import {StatsSection} from "@/components/profile/StatsSection";
import {PageHeader} from "@/components/PageHeader";
import {CardSkeleton} from "@/components/Skeleton";
import {UserCircle} from "lucide-react";

export function UserProfile() {
    const {name} = useParams<{ name: string }>();

    const {data, isPending, isError, error} = useQuery({
        queryKey: ["player-profile", name],
        queryFn: () => fetchPlayerProfile(name!),
        enabled: !!name,
    });

    if (isPending)
        return (
            <div className="space-y-6">
                <PageHeader icon={UserCircle} title={name ?? ""} description="プレイヤー情報"/>
                <CardSkeleton count={2}/>
            </div>
        );

    if (isError)
        return (
            <div className="text-destructive">
                {error.message}
            </div>
        );

    const {player, levels, stats, milestones} = data;

    return (
        <div className="space-y-6">
            <PageHeader
                icon={UserCircle}
                title={`${player.title ? `[${player.title}] ` : ""}${player.name}`}
                description="プレイヤー情報"
            />

            {/* Player Info (残高なし) */}
            <section className="dango-fade-in dango-stagger-1 grid gap-4 sm:grid-cols-2">
                <Card className="border-t-3 border-t-primary/60">
                    <CardHeader className="pb-2">
                        <CardDescription>プレイヤー名</CardDescription>
                        <CardTitle className="text-xl">
                            {player.title && (
                                <span className="text-muted-foreground mr-1">
                                    [{player.title}]
                                </span>
                            )}
                            {player.name}
                        </CardTitle>
                    </CardHeader>
                </Card>
                <Card className="border-t-3 border-t-sky-400/60">
                    <CardHeader className="pb-2">
                        <CardDescription>総プレイ時間</CardDescription>
                        <CardTitle className="text-xl">
                            {formatPlaytime(stats.playtimeSeconds)}
                        </CardTitle>
                    </CardHeader>
                </Card>
            </section>

            {/* Levels */}
            <div className="dango-fade-in dango-stagger-2">
                <LevelsSection levels={levels}/>
            </div>

            {/* Milestones */}
            {milestones && (
                <div className="dango-fade-in dango-stagger-3">
                    <MilestonesSection milestones={milestones}/>
                </div>
            )}

            {/* Stats Tables */}
            <StatsSection stats={stats}/>
        </div>
    );
}
