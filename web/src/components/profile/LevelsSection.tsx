import {Card, CardDescription, CardHeader} from "@/components/ui/card";
import {Progress} from "@/components/ui/progress";
import {Badge} from "@/components/ui/badge";
import type {LevelInfo, LevelType} from "@/types/api";

const levelColors: Record<LevelType, string> = {
    MINER: "bg-amber-600",
    CITIZEN: "bg-blue-600",
    MERCHANT: "bg-emerald-600",
    BUILDER: "bg-purple-600",
    SLAYER: "bg-red-600",
};

const levelDescriptions: Record<LevelType, string> = {
    MINER: "ブロックを採掘した総数で上がります（サバイバルモードのみ）",
    CITIZEN: "サーバーでの累計プレイ時間に応じて上がります",
    MERCHANT: "ショップでの売買取引の回数に応じて上がります（サバイバルモードのみ）",
    BUILDER: "ブロックを設置した総数で上がります",
    SLAYER: "モンスターやMobを倒した総数で上がります（サバイバルモードのみ）",
};

export function LevelsSection({levels}: { levels: LevelInfo[] }) {
    return (
        <section className="space-y-3">
            <h3 className="text-lg font-semibold dango-section-title">レベル</h3>
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                {levels.map((level) => {
                    const progressPercent =
                        level.nextLevelValue != null
                            ? Math.min(
                                100,
                                (level.currentValue / level.nextLevelValue) * 100
                            )
                            : 100;
                    return (
                        <Card key={level.type} className={`dango-card-hover level-border-${level.type}`}>
                            <CardHeader className="pb-3">
                                <div className="flex items-center justify-between">
                                    <CardDescription>{level.displayName}</CardDescription>
                                    <Badge className={`${levelColors[level.type]} text-white`}>
                                        Lv.{level.level}
                                    </Badge>
                                </div>
                                <p className="text-xs text-muted-foreground mt-1">
                                    {levelDescriptions[level.type]}
                                </p>
                                <Progress value={progressPercent} className="h-2"/>
                                <p className="text-xs text-muted-foreground">
                                    {level.currentValue.toLocaleString()}
                                    {level.nextLevelValue != null &&
                                        ` / ${level.nextLevelValue.toLocaleString()}`}
                                    {level.nextLevelValue == null && " (MAX)"}
                                </p>
                            </CardHeader>
                        </Card>
                    );
                })}
            </div>
        </section>
    );
}
