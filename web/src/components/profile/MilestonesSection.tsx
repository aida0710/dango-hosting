import {Progress} from "@/components/ui/progress";
import type {PlayerMilestonesResponse} from "@/types/api";

export function MilestonesSection({milestones}: { milestones: PlayerMilestonesResponse }) {
    return (
        <section className="space-y-3">
            <div className="flex items-center justify-between">
                <h3 className="text-lg font-semibold dango-section-title">マイルストーン</h3>
                <span className="text-sm text-muted-foreground">
                    {milestones.achievedCount}/{milestones.totalCount}
                </span>
            </div>
            <Progress
                value={(milestones.achievedCount / milestones.totalCount) * 100}
                className="h-2"
            />
            <p className="text-xs text-muted-foreground">
                ※ ブロック採掘・Mob討伐に関するマイルストーンはサバイバルモードのサーバーでのみ判定されます
            </p>
            <div className="grid gap-2 sm:grid-cols-2">
                {milestones.milestones.map((entry) => (
                    <div
                        key={entry.milestone}
                        className={`flex items-center gap-2 rounded-md border p-3 ${
                            entry.achieved
                                ? "milestone-achieved"
                                : "milestone-locked"
                        }`}
                    >
                        <span className={`inline-flex items-center justify-center w-6 h-6 rounded-full text-xs ${
                            entry.achieved
                                ? "bg-primary/15 text-primary"
                                : "bg-muted text-muted-foreground"
                        }`}>
                            {entry.achieved ? "\u2714" : "\u2716"}
                        </span>
                        <span className="text-sm">{entry.displayName}</span>
                    </div>
                ))}
            </div>
        </section>
    );
}
