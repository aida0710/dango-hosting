import {Outlet} from "react-router";
import {Header} from "./Header";

export function Layout() {
    return (
        <div
            className="dango-grain dango-bg min-h-screen text-foreground"
            style={{fontFamily: "'Zen Maru Gothic', system-ui, sans-serif"}}
        >
            <a href="#main"
               className="sr-only focus:not-sr-only focus:absolute focus:top-2 focus:left-2 focus:z-50 focus:rounded focus:bg-primary focus:px-4 focus:py-2 focus:text-primary-foreground">
                メインコンテンツへスキップ
            </a>
            <Header/>
            <main id="main" className="container mx-auto px-4 py-6">
                <Outlet/>
            </main>
        </div>
    );
}
