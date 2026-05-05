import {useState} from "react";
import {useMutation, useQuery, useQueryClient} from "@tanstack/react-query";
import {Card, CardDescription, CardHeader, CardTitle,} from "@/components/ui/card";
import {Table, TableBody, TableCell, TableHead, TableHeader, TableRow,} from "@/components/ui/table";
import {Button} from "@/components/ui/button";
import {Input} from "@/components/ui/input";
import {Label} from "@/components/ui/label";
import {fetchMyStats, fetchMyTransactions, transferMoney} from "@/api/client";
import {formatPlaytime} from "@/lib/format";
import {PageHeader} from "@/components/PageHeader";
import {CardSkeleton} from "@/components/Skeleton";
import {Link} from "react-router";
import {ExternalLink, User} from "lucide-react";

export function MyPage() {
    const {data, isPending, isError, error} = useQuery({
        queryKey: ["my-stats"],
        queryFn: fetchMyStats,
    });

    if (isPending)
        return (
            <div className="space-y-6">
                <PageHeader icon={User} title="マイページ" description="あなたの統計情報"/>
                <CardSkeleton count={3}/>
            </div>
        );

    if (isError)
        return (
            <div className="text-destructive">
                <p>{error.message}</p>
                <a href="/login" className="underline text-primary mt-2 inline-block">ログインページへ</a>
            </div>
        );

    const {player, stats} = data;

    return (
        <div className="space-y-6">
            <PageHeader icon={User} title="マイページ" description="あなたの統計情報"/>

            {/* Player Info */}
            <section className="dango-fade-in dango-stagger-1 grid gap-4 sm:grid-cols-3">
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
                <Card className="border-t-3 border-t-emerald-500/60">
                    <CardHeader className="pb-2">
                        <CardDescription>残高</CardDescription>
                        <CardTitle className="text-xl text-primary">
                            ${player.balance.toLocaleString()}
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

            {/* Public Profile Link */}
            <div className="dango-fade-in dango-stagger-2">
                <Link
                    to={`/user/${player.name}`}
                    className="inline-flex items-center gap-1.5 text-sm text-primary hover:underline"
                >
                    <ExternalLink className="h-4 w-4"/>
                    公開プロフィールを見る
                </Link>
            </div>

            {/* Transfer & Transaction History */}
            <div className="dango-fade-in dango-stagger-3">
                <TransferSection/>
            </div>
            <div className="dango-fade-in dango-stagger-4">
                <TransactionHistorySection/>
            </div>
        </div>
    );
}

function TransferSection() {
    const queryClient = useQueryClient();
    const [toName, setToName] = useState("");
    const [amount, setAmount] = useState("");
    const [message, setMessage] = useState<{text: string; success: boolean} | null>(null);

    const mutation = useMutation({
        mutationFn: () => transferMoney(toName, Number(amount)),
        onSuccess: (data) => {
            if (data.success) {
                setMessage({text: `送金成功！ 残高: $${data.fromBalance?.toLocaleString()}`, success: true});
                setToName("");
                setAmount("");
                queryClient.invalidateQueries({queryKey: ["my-stats"]});
                queryClient.invalidateQueries({queryKey: ["my-transactions"]});
            } else {
                setMessage({text: data.message, success: false});
            }
        },
        onError: (err: Error) => {
            setMessage({text: err.message, success: false});
        },
    });

    const handleSubmit = (e: React.FormEvent) => {
        e.preventDefault();
        const amt = Number(amount);
        if (!toName.trim() || !amt || amt <= 0) return;
        setMessage(null);
        mutation.mutate();
    };

    return (
        <section className="space-y-3">
            <h3 className="text-lg font-semibold dango-section-title">送金</h3>
            <Card>
                <CardHeader>
                    <form onSubmit={handleSubmit} className="flex flex-col gap-3 sm:flex-row sm:items-end">
                        <div className="space-y-1 flex-1">
                            <Label htmlFor="toName">送金先プレイヤー名</Label>
                            <Input
                                id="toName"
                                value={toName}
                                onChange={(e) => setToName(e.target.value)}
                                placeholder="プレイヤー名"
                            />
                        </div>
                        <div className="space-y-1 w-32">
                            <Label htmlFor="amount">金額</Label>
                            <Input
                                id="amount"
                                type="number"
                                min={1}
                                value={amount}
                                onChange={(e) => setAmount(e.target.value)}
                                placeholder="0"
                            />
                        </div>
                        <Button type="submit" disabled={mutation.isPending}>
                            {mutation.isPending ? "送金中..." : "送金"}
                        </Button>
                    </form>
                    {message && (
                        <p className={`text-sm mt-2 ${message.success ? "text-green-600" : "text-destructive"}`}>
                            {message.text}
                        </p>
                    )}
                </CardHeader>
            </Card>
        </section>
    );
}

function TransactionHistorySection() {
    const {data, isPending} = useQuery({
        queryKey: ["my-transactions"],
        queryFn: () => fetchMyTransactions(20),
    });

    if (isPending) return <p className="text-muted-foreground text-sm">取引履歴を読み込み中…</p>;
    if (!data || data.transactions.length === 0) return null;

    return (
        <section className="space-y-3">
            <h3 className="text-lg font-semibold dango-section-title">取引履歴</h3>
            <Card className="overflow-hidden">
                <Table>
                    <TableHeader>
                        <TableRow>
                            <TableHead>日時</TableHead>
                            <TableHead>理由</TableHead>
                            <TableHead className="text-right">金額</TableHead>
                            <TableHead className="text-right">残高</TableHead>
                        </TableRow>
                    </TableHeader>
                    <TableBody>
                        {data.transactions.map((tx) => (
                            <TableRow key={tx.id}>
                                <TableCell className="text-xs text-muted-foreground whitespace-nowrap">
                                    {new Date(tx.timestamp).toLocaleString("ja-JP")}
                                </TableCell>
                                <TableCell className="text-sm">{tx.reason}</TableCell>
                                <TableCell
                                    className={`text-right tabular-nums font-medium ${
                                        tx.amount >= 0 ? "text-green-600" : "text-red-500"
                                    }`}
                                >
                                    {tx.amount >= 0 ? "+" : ""}{tx.amount.toLocaleString()}
                                </TableCell>
                                <TableCell className="text-right tabular-nums text-muted-foreground">
                                    ${tx.balanceAfter.toLocaleString()}
                                </TableCell>
                            </TableRow>
                        ))}
                    </TableBody>
                </Table>
            </Card>
        </section>
    );
}
