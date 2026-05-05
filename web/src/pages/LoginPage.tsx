import {useState} from "react";
import {useNavigate} from "react-router";
import {Card, CardDescription, CardHeader, CardTitle,} from "@/components/ui/card";
import {Button} from "@/components/ui/button";
import {Input} from "@/components/ui/input";
import {Label} from "@/components/ui/label";
import {verifyCode} from "@/api/client";
import {KeyRound} from "lucide-react";

export function LoginPage() {
    const [code, setCode] = useState("");
    const [error, setError] = useState<string | null>(null);
    const [loading, setLoading] = useState(false);
    const navigate = useNavigate();

    const handleSubmit = async (e: React.FormEvent) => {
        e.preventDefault();
        setError(null);
        setLoading(true);
        try {
            const result = await verifyCode(code.trim());
            localStorage.setItem("token", result.token);
            localStorage.setItem("playerName", result.playerName);
            window.dispatchEvent(new Event("auth-change"));
            navigate("/mypage");
        } catch (err) {
            setError(err instanceof Error ? err.message : "ログインに失敗しました。");
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="flex justify-center pt-12">
            <div className="dango-fade-in w-full max-w-md">
                <div className="flex justify-center mb-4">
                    <div className="inline-flex items-center justify-center w-14 h-14 rounded-full bg-primary/10">
                        <KeyRound className="h-7 w-7 text-primary"/>
                    </div>
                </div>
                <Card className="shadow-lg border-t-3 border-t-primary">
                    <CardHeader>
                        <CardTitle className="text-xl">ログイン</CardTitle>
                        <CardDescription>
                            ゲーム内で <code className="text-foreground font-mono">/dango web</code>{" "}
                            を実行して取得した6桁のコードを入力してください。
                        </CardDescription>
                    </CardHeader>
                    <form onSubmit={handleSubmit} className="px-6 pb-6 space-y-4">
                        <div className="space-y-2">
                            <Label htmlFor="code">認証コード</Label>
                            <Input
                                id="code"
                                name="code"
                                type="text"
                                inputMode="numeric"
                                autoComplete="one-time-code"
                                spellCheck={false}
                                placeholder="123456"
                                maxLength={6}
                                value={code}
                                onChange={(e) => setCode(e.target.value)}
                            />
                        </div>
                        {error && <p className="text-sm text-destructive">{error}</p>}
                        <Button type="submit" className="w-full" disabled={loading || code.trim().length === 0}>
                            {loading ? "認証中…" : "ログイン"}
                        </Button>
                    </form>
                </Card>
            </div>
        </div>
    );
}
