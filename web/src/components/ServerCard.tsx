import {Link} from "react-router";
import {Card, CardContent, CardHeader, CardTitle} from "@/components/ui/card";
import {ServerStatusBadge} from "@/components/ServerStatusBadge";
import {accessModeLabels, gamemodeLabels, templateLabels} from "@/lib/labels";
import {formatDate} from "@/lib/format";
import type {ServerResponse} from "@/types/api";

export function ServerCard({server}: { server: ServerResponse }) {
    return (
        <Link to={`/servers/${server.name}`}>
            <Card className="dango-card-hover cursor-pointer border-l-3 border-l-primary/30">
                <CardHeader className="pb-2">
                    <div className="flex items-center justify-between">
                        <CardTitle className="text-base">{server.name}</CardTitle>
                        <ServerStatusBadge status={server.status}/>
                    </div>
                    {server.ownerName && (
                        <p className="text-xs text-muted-foreground">by {server.ownerName}</p>
                    )}
                </CardHeader>
                <CardContent className="space-y-1 text-sm text-muted-foreground">
                    <div className="flex justify-between">
            <span>
              {templateLabels[server.template] ?? server.template}
            </span>
                        <span>
              {gamemodeLabels[server.gamemode] ?? server.gamemode}
            </span>
                    </div>
                    <div className="flex justify-between">
            <span>
              {server.playerCount} / {server.maxPlayers} プレイヤー
            </span>
                        <span>
              {accessModeLabels[server.accessMode] ?? server.accessMode}
            </span>
                    </div>
                    <div className="flex justify-between text-xs">
                        {server.createdAt && (
                            <span>作成: {formatDate(server.createdAt)}</span>
                        )}
                        <span className="flex items-center gap-1">
                            <span className="text-red-500">&hearts;</span>
                            {server.likeCount}
                        </span>
                    </div>
                </CardContent>
            </Card>
        </Link>
    );
}
