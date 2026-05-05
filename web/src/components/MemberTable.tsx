import {Link} from "react-router";
import {Table, TableBody, TableCell, TableHead, TableHeader, TableRow,} from "@/components/ui/table";
import {Badge} from "@/components/ui/badge";
import {gamemodeLabels, roleLabels} from "@/lib/labels";
import type {MemberResponse} from "@/types/api";

export function MemberTable({members}: { members: MemberResponse[] }) {
    if (members.length === 0) {
        return <p className="text-sm text-muted-foreground">メンバーなし</p>;
    }

    return (
        <Table>
            <TableHeader>
                <TableRow>
                    <TableHead>プレイヤー</TableHead>
                    <TableHead>ロール</TableHead>
                    <TableHead>ゲームモード</TableHead>
                </TableRow>
            </TableHeader>
            <TableBody>
                {members.map((member) => (
                    <TableRow key={member.playerUuid}>
                        <TableCell className="font-medium">
                            <Link to={`/user/${member.playerName}`} className="hover:underline text-primary">
                                {member.playerName}
                            </Link>
                        </TableCell>
                        <TableCell>
                            <Badge variant="outline">
                                {roleLabels[member.role] ?? member.role}
                            </Badge>
                        </TableCell>
                        <TableCell className="text-muted-foreground">
                            {member.gamemodeOverride
                                ? (gamemodeLabels[member.gamemodeOverride] ??
                                    member.gamemodeOverride)
                                : "デフォルト"}
                        </TableCell>
                    </TableRow>
                ))}
            </TableBody>
        </Table>
    );
}
