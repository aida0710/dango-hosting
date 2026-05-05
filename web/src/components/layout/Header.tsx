import {NavLink, useLocation, useNavigate} from "react-router";
import {useEffect, useMemo, useState} from "react";
import {Menu, X} from "lucide-react";

export function Header() {
    const navigate = useNavigate();
    const location = useLocation();
    const [playerName, setPlayerName] = useState<string | null>(
        () => localStorage.getItem("playerName")
    );
    const [menuOpen, setMenuOpen] = useState(false);

    useEffect(() => {
        const sync = () => setPlayerName(localStorage.getItem("playerName"));
        window.addEventListener("storage", sync);
        window.addEventListener("auth-change", sync);
        return () => {
            window.removeEventListener("storage", sync);
            window.removeEventListener("auth-change", sync);
        };
    }, []);

    // ページ遷移時にメニューを閉じる
    useEffect(() => {
        setMenuOpen(false);
    }, [location.pathname]);

    const handleLogout = () => {
        localStorage.removeItem("token");
        localStorage.removeItem("playerName");
        setPlayerName(null);
        window.dispatchEvent(new Event("auth-change"));
        navigate("/dashboard");
    };

    const navItems = useMemo(() => {
        const items = [
            {to: "/", label: "ホーム"},
            {to: "/dashboard", label: "ダッシュボード"},
            {to: "/servers", label: "サーバー一覧"},
            {to: "/leaderboard", label: "ランキング"},
            {to: "/search", label: "プレイヤー検索"},
            {to: "/bans", label: "BANリスト"},
        ];
        if (playerName) {
            items.push({to: "/mypage", label: "マイページ"});
        }
        return items;
    }, [playerName]);

    return (
        <header className="sticky top-0 border-b border-border bg-card/80 backdrop-blur-md z-40">
            <div className="container mx-auto flex h-14 items-center justify-between px-4">
                {/* ロゴ */}
                <a href="/" className="text-lg font-black tracking-tight text-primary">
                    Dango
                </a>

                {/* デスクトップナビ */}
                <nav className="hidden md:flex gap-1 ml-6" aria-label="メインナビゲーション">
                    {navItems.map(({to, label}) => (
                        <NavLink
                            key={to}
                            to={to}
                            end={to === "/"}
                            className={({isActive}) =>
                                `text-sm px-3 py-1.5 rounded-full transition-colors ${
                                    isActive
                                        ? "bg-accent text-accent-foreground font-bold"
                                        : "text-muted-foreground hover:text-foreground hover:bg-accent/50"
                                }`
                            }
                        >
                            {label}
                        </NavLink>
                    ))}
                </nav>

                {/* デスクトップ右側 */}
                <div className="hidden md:flex items-center gap-2 ml-auto">
                    {playerName ? (
                        <>
                            <span className="text-sm font-medium text-foreground/70">{playerName}</span>
                            <button
                                onClick={handleLogout}
                                className="text-sm text-muted-foreground hover:text-foreground px-3 py-1 rounded-full hover:bg-accent/50 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2"
                            >
                                ログアウト
                            </button>
                        </>
                    ) : (
                        <NavLink
                            to="/login"
                            className="text-sm font-bold px-4 py-1.5 rounded-full bg-primary text-primary-foreground hover:bg-primary/90 transition-colors"
                        >
                            ログイン
                        </NavLink>
                    )}
                </div>

                {/* モバイルハンバーガー */}
                <button
                    onClick={() => setMenuOpen(!menuOpen)}
                    className="md:hidden p-2 rounded-lg text-muted-foreground hover:text-foreground hover:bg-accent/50 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
                    aria-label={menuOpen ? "メニューを閉じる" : "メニューを開く"}
                    aria-expanded={menuOpen}
                >
                    {menuOpen ? <X className="h-5 w-5"/> : <Menu className="h-5 w-5"/>}
                </button>
            </div>

            {/* モバイルメニュー */}
            {menuOpen && (
                <div className="md:hidden border-t border-border bg-card/95 backdrop-blur-md">
                    <nav className="container mx-auto px-4 py-3 flex flex-col gap-1"
                         aria-label="モバイルナビゲーション">
                        {navItems.map(({to, label}) => (
                            <NavLink
                                key={to}
                                to={to}
                                end={to === "/"}
                                className={({isActive}) =>
                                    `text-sm px-4 py-2.5 rounded-xl transition-colors ${
                                        isActive
                                            ? "bg-accent text-accent-foreground font-bold"
                                            : "text-muted-foreground hover:text-foreground hover:bg-accent/50"
                                    }`
                                }
                            >
                                {label}
                            </NavLink>
                        ))}
                        <div className="border-t border-border mt-2 pt-2">
                            {playerName ? (
                                <div className="flex items-center justify-between px-4 py-2">
                                    <span className="text-sm font-medium text-foreground/70">{playerName}</span>
                                    <button
                                        onClick={handleLogout}
                                        className="text-sm text-muted-foreground hover:text-foreground px-3 py-1 rounded-full hover:bg-accent/50 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2"
                                    >
                                        ログアウト
                                    </button>
                                </div>
                            ) : (
                                <NavLink
                                    to="/login"
                                    className="block text-center text-sm font-bold px-4 py-2.5 rounded-xl bg-primary text-primary-foreground hover:bg-primary/90 transition-colors"
                                >
                                    ログイン
                                </NavLink>
                            )}
                        </div>
                    </nav>
                </div>
            )}
        </header>
    );
}
