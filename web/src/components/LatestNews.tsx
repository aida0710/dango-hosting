import {useEffect, useState} from "react";
import {Megaphone, ArrowRight} from "lucide-react";

interface NewsItem {
    title: string;
    link: string;
    date: string;
    description: string;
}

function parseRss(xml: string): NewsItem[] {
    const parser = new DOMParser();
    const doc = parser.parseFromString(xml, "text/xml");
    const items = doc.querySelectorAll("item");
    return Array.from(items).map((item) => ({
        title: item.querySelector("title")?.textContent ?? "",
        link: item.querySelector("link")?.textContent ?? "",
        date: item.querySelector("pubDate")?.textContent ?? "",
        description: item.querySelector("description")?.textContent ?? "",
    }));
}

function formatDate(dateStr: string): string {
    const d = new Date(dateStr);
    return d.toLocaleDateString("ja-JP", {year: "numeric", month: "long", day: "numeric"});
}

export function LatestNews() {
    const [news, setNews] = useState<NewsItem | null>(null);

    useEffect(() => {
        fetch("/blog/rss.xml")
            .then((res) => {
                if (!res.ok) throw new Error("fetch failed");
                return res.text();
            })
            .then((xml) => {
                const items = parseRss(xml);
                if (items.length > 0) setNews(items[0]);
            })
            .catch(() => {});
    }, []);

    if (!news) return null;

    return (
        <a
            href={news.link}
            className="home-fade-in group block rounded-2xl p-5 md:p-6 transition-all duration-300 hover:shadow-lg hover:-translate-y-0.5 max-w-3xl mx-auto"
            style={{
                background: "white",
                border: "1.5px solid rgba(74, 124, 89, 0.12)",
                boxShadow: "0 1px 8px rgba(74, 124, 89, 0.06)",
                animationDelay: "0.35s",
            }}
        >
            <div className="flex items-start gap-4">
                <div
                    className="shrink-0 flex h-10 w-10 items-center justify-center rounded-xl transition-transform duration-300 group-hover:scale-110"
                    style={{background: "rgba(127, 176, 105, 0.12)"}}
                >
                    <Megaphone className="h-5 w-5" style={{color: "var(--dango)"}} aria-hidden="true"/>
                </div>
                <div className="flex-1 min-w-0">
                    <div className="flex items-center gap-2 mb-1">
                        <span
                            className="text-[10px] font-bold tracking-wider uppercase px-2 py-0.5 rounded-full"
                            style={{background: "rgba(127, 176, 105, 0.1)", color: "var(--dango)"}}
                        >
                            お知らせ
                        </span>
                        <span className="text-xs" style={{color: "var(--bark)", opacity: 0.45}}>
                            {formatDate(news.date)}
                        </span>
                    </div>
                    <h3
                        className="text-sm md:text-base font-bold truncate group-hover:text-[var(--dango)] transition-colors"
                        style={{color: "var(--dango-deep)"}}
                    >
                        {news.title}
                    </h3>
                    <p className="text-xs mt-1 truncate" style={{color: "var(--bark)", opacity: 0.55}}>
                        {news.description}
                    </p>
                </div>
                <ArrowRight
                    className="shrink-0 h-4 w-4 mt-3 opacity-0 group-hover:opacity-70 -translate-x-1 group-hover:translate-x-0 transition-all duration-300"
                    style={{color: "var(--dango)"}}
                    aria-hidden="true"
                />
            </div>
        </a>
    );
}
