import {Link} from "react-router";
import {useState} from "react";
import {
    ArrowRight,
    Check,
    Coins,
    Copy,
    Gamepad2,
    Globe,
    HardDriveDownload,
    Monitor,
    Rocket,
    Server,
    Shield,
    Star,
    Tag,
    Trophy,
    Award,
    Users,
} from "lucide-react";
import {LatestNews} from "../components/LatestNews";

const SERVER_ADDRESS = import.meta.env.VITE_SERVER_ADDRESS ?? "play.example.com";

const features = [
    {
        icon: Server,
        tag: "Servers",
        title: "自由なサーバー作成",
        description:
            "ゲーム内コマンドで自分だけのサーバーを作成。ロビーから各サーバーへ自由に行き来できます。",
        accent: "#7fb069",
        accentBg: "rgba(127, 176, 105, 0.12)",
    },
    {
        icon: Coins,
        tag: "Economy",
        title: "経済システム",
        description:
            "通貨を稼いでショップで取引しよう。プレイヤー間での送金にも対応しています。",
        accent: "#e9c46a",
        accentBg: "rgba(233, 196, 106, 0.12)",
    },
    {
        icon: Star,
        tag: "Levels",
        title: "レベルシステム",
        description:
            "MINER・CITIZEN・MERCHANT・BUILDER・SLAYERの5種の専門レベルで成長を実感。",
        accent: "#b8a9c9",
        accentBg: "rgba(184, 169, 201, 0.15)",
    },
    {
        icon: Tag,
        tag: "Titles",
        title: "カスタム称号",
        description:
            "自分だけのオリジナル称号を付けよう。チャットやプレイヤーリストに表示されます。",
        accent: "#e8998d",
        accentBg: "rgba(232, 153, 141, 0.12)",
    },
    {
        icon: Trophy,
        tag: "Ranking",
        title: "ランキング",
        description:
            "カテゴリ別のトッププレイヤーを目指せ。Webダッシュボードからいつでもチェック。",
        accent: "#6b4f3a",
        accentBg: "rgba(107, 79, 58, 0.08)",
    },
    {
        icon: Globe,
        tag: "Dashboard",
        title: "Webダッシュボード",
        description:
            "ブラウザから統計やサーバー情報をいつでもチェック。マイページから詳細な統計も。",
        accent: "#8ecae6",
        accentBg: "rgba(142, 202, 230, 0.12)",
    },
    {
        icon: HardDriveDownload,
        tag: "Backup",
        title: "ワールドバックアップ",
        description:
            "いつでもWebからワールドデータをダウンロード。大切な建築物をローカルに保存。",
        accent: "#5b9279",
        accentBg: "rgba(91, 146, 121, 0.12)",
    },
    {
        icon: Shield,
        tag: "Access",
        title: "アクセス管理",
        description:
            "公開・非公開・パスワードで参加者を管理。安全にサーバーを運営できます。",
        accent: "#7c6f9c",
        accentBg: "rgba(124, 111, 156, 0.12)",
    },
];

const steps = [
    {
        icon: Monitor,
        num: "1",
        title: "Minecraftを起動",
        description: "Java Edition を用意しよう",
    },
    {
        icon: Gamepad2,
        num: "2",
        title: "アドレスを追加",
        description: `マルチプレイから追加`,
    },
    {
        icon: Rocket,
        num: "3",
        title: "冒険開始！",
        description: "仲間と世界を探検しよう",
    },
];

function WaveDivider({
    fill,
    flip,
}: {
    fill: string;
    flip?: boolean;
}) {
    return (
        <svg
            className="home-wave"
            viewBox="0 0 1440 60"
            preserveAspectRatio="none"
            aria-hidden="true"
            style={flip ? {transform: "scaleY(-1)"} : undefined}
        >
            <path
                d="M0,20 C240,55 480,0 720,30 C960,60 1200,10 1440,25 L1440,60 L0,60 Z"
                fill={fill}
            />
        </svg>
    );
}

function FeatureCard({
    feature,
    index,
}: {
    feature: (typeof features)[number];
    index: number;
}) {
    return (
        <div
            className="home-fade-in home-feature-card group relative rounded-2xl p-6 transition-all duration-300"
            style={{
                animationDelay: `${0.06 * index}s`,
                background: "white",
                border: `1.5px solid ${feature.accent}18`,
            }}
        >
            {/* アイコン */}
            <div
                className="mb-4 flex h-12 w-12 items-center justify-center rounded-xl transition-transform duration-300 group-hover:scale-110"
                style={{
                    background: `linear-gradient(135deg, ${feature.accentBg}, ${feature.accent}08)`,
                }}
            >
                <feature.icon
                    className="h-6 w-6"
                    style={{color: feature.accent}}
                    aria-hidden="true"
                />
            </div>

            {/* タグ */}
            <div
                className="inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-[10px] font-bold tracking-wider uppercase mb-3"
                style={{
                    background: feature.accentBg,
                    color: feature.accent,
                }}
            >
                {feature.tag}
            </div>

            {/* タイトル */}
            <h3
                className="text-lg font-black mb-2 leading-snug"
                style={{color: "var(--dango-deep)"}}
            >
                {feature.title}
            </h3>

            {/* 説明 */}
            <p
                className="text-sm leading-relaxed"
                style={{color: "var(--bark)", opacity: 0.65}}
            >
                {feature.description}
            </p>
        </div>
    );
}

export function HomePage() {
    const [copied, setCopied] = useState(false);

    const handleCopy = async () => {
        await navigator.clipboard.writeText(SERVER_ADDRESS);
        setCopied(true);
        setTimeout(() => setCopied(false), 2000);
    };

    return (
        <div className="home-page home-grain">
            {/* ── Hero ── */}
            <section className="home-hero relative overflow-hidden pb-0 pt-16 md:pt-28">
                {/* Floating blobs */}
                <div
                    className="home-blob"
                    style={{
                        width: 340,
                        height: 340,
                        top: "-5%",
                        left: "8%",
                        background: "var(--dango-light)",
                    }}
                />
                <div
                    className="home-blob"
                    style={{
                        width: 260,
                        height: 260,
                        bottom: "10%",
                        right: "5%",
                        background: "var(--petal)",
                        animationDelay: "-7s",
                    }}
                />
                <div
                    className="home-blob"
                    style={{
                        width: 200,
                        height: 200,
                        top: "40%",
                        left: "55%",
                        background: "var(--honey)",
                        animationDelay: "-13s",
                    }}
                />

                <div className="container mx-auto px-4 text-center relative z-10 pb-20 md:pb-28">
                    <h1
                        className="home-fade-in text-4xl md:text-6xl lg:text-7xl font-black tracking-tight mb-4"
                        style={{color: "var(--dango-deep)", animationDelay: "0.1s"}}
                    >
                        Dango
                    </h1>

                    <p
                        className="home-fade-in text-lg md:text-xl mb-10 max-w-xl mx-auto font-medium leading-relaxed"
                        style={{color: "var(--bark)", opacity: 0.7, animationDelay: "0.2s"}}
                    >
                        みんなで遊ぶ、もっと楽しいサバイバル・クリエイティブ
                        <br className="hidden sm:block"/>
                        <span className="text-base">経済・レベル・ランキングで広がるマルチプレイ</span>
                    </p>

                    {/* Server address + Bedrock link */}
                    <div
                        className="home-fade-in flex flex-col sm:flex-row items-center justify-center gap-3"
                        style={{animationDelay: "0.3s"}}
                    >
                        <div
                            className="inline-flex items-center gap-3 rounded-full px-6 py-3.5 shadow-md"
                            style={{
                                background: "white",
                                border: "2px solid var(--dango-light)",
                            }}
                        >
                            <code
                                className="text-base md:text-lg font-bold tracking-wide"
                                style={{color: "var(--dango-deep)"}}
                            >
                                {SERVER_ADDRESS}
                            </code>
                            <button
                                onClick={handleCopy}
                                className="p-2 rounded-lg transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-2"
                                style={
                                    {
                                        "--tw-ring-color": "var(--dango)",
                                        background: copied
                                            ? "var(--dango-light)"
                                            : "var(--cream-dark)",
                                        color: copied ? "white" : "var(--dango-deep)",
                                    } as React.CSSProperties
                                }
                                aria-label="サーバーアドレスをコピー"
                            >
                                {copied ? (
                                    <Check className="h-4 w-4" aria-hidden="true"/>
                                ) : (
                                    <Copy className="h-4 w-4" aria-hidden="true"/>
                                )}
                            </button>
                        </div>
                    </div>
                    <p
                        aria-live="polite"
                        className="text-sm mt-3 h-5 font-medium"
                        style={{color: "var(--dango)"}}
                    >
                        {copied ? "コピーしました！" : ""}
                    </p>
                </div>

                <WaveDivider fill="var(--cream-dark)"/>
            </section>

            {/* ── Latest News ── */}
            <section style={{background: "var(--cream-dark)"}} className="pb-0">
                <div className="container mx-auto px-4 pt-10">
                    <LatestNews/>
                </div>
            </section>

            {/* ── Highlights strip ── */}
            <section style={{background: "var(--cream-dark)"}} className="pb-0">
                <div className="container mx-auto px-4 pt-14 pb-16">
                    <div className="grid grid-cols-2 md:grid-cols-4 gap-4 max-w-3xl mx-auto">
                        {[
                            {icon: Server, label: "サーバー作成", value: "ゲーム内で作成"},
                            {icon: Coins, label: "経済システム", value: "通貨 & ショップ"},
                            {icon: Star, label: "レベル", value: "5種の専門"},
                            {icon: Trophy, label: "ランキング", value: "カテゴリ別"},
                            {icon: Tag, label: "称号", value: "カスタム称号"},
                            {icon: Award, label: "マイルストーン", value: "実績解除"},
                            {icon: Users, label: "サーバー招待", value: "共同管理"},
                            {icon: Globe, label: "Webダッシュボード", value: "統計・情報"},
                        ].map((item, i) => (
                            <div
                                key={item.label}
                                className="home-fade-in rounded-2xl p-4 text-center"
                                style={{
                                    background: "white",
                                    border: "1px solid rgba(74, 124, 89, 0.08)",
                                    boxShadow: "0 1px 8px rgba(74, 124, 89, 0.05)",
                                    animationDelay: `${0.05 * i}s`,
                                }}
                            >
                                <item.icon
                                    className="h-5 w-5 mx-auto mb-2"
                                    style={{color: "var(--dango)"}}
                                    aria-hidden="true"
                                />
                                <div
                                    className="text-sm font-bold mb-0.5"
                                    style={{color: "var(--dango-deep)"}}
                                >
                                    {item.value}
                                </div>
                                <div
                                    className="text-xs"
                                    style={{color: "var(--bark)", opacity: 0.5}}
                                >
                                    {item.label}
                                </div>
                            </div>
                        ))}
                    </div>
                </div>

                <WaveDivider fill="var(--cream)"/>
            </section>

            {/* ── Features (card grid) ── */}
            <section style={{background: "var(--cream)"}}>
                <div className="container mx-auto px-4 pt-16 pb-8">
                    <h2
                        className="home-fade-in text-2xl md:text-4xl font-black text-center mb-4"
                        style={{color: "var(--dango-deep)"}}
                    >
                        Dango の特徴
                    </h2>
                    <p
                        className="home-fade-in text-center mb-14 font-medium"
                        style={{color: "var(--bark)", opacity: 0.6, animationDelay: "0.05s"}}
                    >
                        サバイバルをもっと楽しくする仕組み
                    </p>

                    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 max-w-5xl mx-auto pb-16">
                        {features.map((feature, i) => (
                            <FeatureCard key={feature.tag} feature={feature} index={i}/>
                        ))}
                    </div>
                </div>
            </section>

            {/* ── How to Join ── */}
            <section style={{background: "var(--cream)"}}>
                <div className="container mx-auto px-4 pt-16 pb-20">
                    <h2
                        className="home-fade-in text-2xl md:text-4xl font-black text-center mb-14"
                        style={{color: "var(--dango-deep)"}}
                    >
                        参加方法
                    </h2>

                    <div
                        className="flex flex-col md:flex-row items-center md:items-start justify-center gap-6 md:gap-0 max-w-3xl mx-auto">
                        {steps.map((s, i) => (
                            <div
                                key={s.num}
                                className={`home-fade-in flex-1 text-center ${
                                    i < steps.length - 1 ? "home-step-connector" : ""
                                }`}
                                style={{animationDelay: `${0.15 * i}s`}}
                            >
                                <div
                                    className="mx-auto mb-4 flex h-16 w-16 items-center justify-center rounded-full shadow-md"
                                    style={{
                                        background: "white",
                                        border: "2.5px solid var(--dango-light)",
                                    }}
                                >
                                    <s.icon
                                        className="h-6 w-6"
                                        style={{color: "var(--dango)"}}
                                        aria-hidden="true"
                                    />
                                </div>
                                <div
                                    className="inline-flex items-center justify-center rounded-full px-3 py-0.5 text-xs font-bold mb-2"
                                    style={{
                                        background: "rgba(127, 176, 105, 0.12)",
                                        color: "var(--dango)",
                                    }}
                                >
                                    STEP {s.num}
                                </div>
                                <h3
                                    className="font-bold mb-1"
                                    style={{color: "var(--dango-deep)"}}
                                >
                                    {s.title}
                                </h3>
                                <p
                                    className="text-sm"
                                    style={{color: "var(--bark)", opacity: 0.7}}
                                >
                                    {s.description}
                                </p>
                            </div>
                        ))}
                    </div>
                </div>
            </section>

            {/* ── CTA ── */}
            <section
                className="relative overflow-hidden"
                style={{
                    background:
                        "linear-gradient(135deg, var(--dango-deep) 0%, var(--dango) 100%)",
                }}
            >
                <div
                    className="home-blob"
                    style={{
                        width: 300,
                        height: 300,
                        top: "-30%",
                        right: "10%",
                        background: "var(--dango-light)",
                        opacity: 0.15,
                    }}
                />
                <div className="container mx-auto px-4 py-20 text-center relative z-10">
                    <h2
                        className="home-fade-in text-2xl md:text-4xl font-black mb-4"
                        style={{color: "var(--cream)"}}
                    >
                        今すぐ参加しよう
                    </h2>
                    <p
                        className="home-fade-in mb-10 font-medium"
                        style={{color: "rgba(254, 250, 224, 0.7)", animationDelay: "0.1s"}}
                    >
                        サーバーの稼働状況はダッシュボードからチェック
                    </p>
                    <Link
                        to="/dashboard"
                        className="home-fade-in home-cta-btn inline-flex items-center gap-2 rounded-full px-8 py-3.5 font-bold text-lg shadow-lg transition-[background-color,box-shadow] duration-300 motion-safe:hover:scale-105 hover:shadow-xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white focus-visible:ring-offset-2 focus-visible:ring-offset-transparent"
                        style={{
                            background: "var(--cream)",
                            color: "var(--dango-deep)",
                            animationDelay: "0.2s",
                        }}
                    >
                        ダッシュボードを見る
                        <ArrowRight className="h-5 w-5" aria-hidden="true"/>
                    </Link>
                </div>
            </section>

            {/* Footer sliver */}
            <footer
                className="py-6 text-center text-xs font-medium"
                style={{background: "var(--cream-dark)", color: "var(--bark)", opacity: 0.5}}
            >
                © 2026 aida0710 — All Rights Reserved.
            </footer>
        </div>
    );
}
