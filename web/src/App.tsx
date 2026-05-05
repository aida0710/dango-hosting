import {createBrowserRouter, RouterProvider} from "react-router";
import {QueryClient, QueryClientProvider} from "@tanstack/react-query";
import {Layout} from "@/components/layout/Layout";
import {HomeLayout} from "@/components/layout/HomeLayout";
import {BanList} from "@/pages/BanList";
import {Dashboard} from "@/pages/Dashboard";
import {HomePage} from "@/pages/HomePage";
import {ServerList} from "@/pages/ServerList";
import {ServerDetail} from "@/pages/ServerDetail";
import {MyPage} from "@/pages/MyPage";
import {LoginPage} from "@/pages/LoginPage";
import {Leaderboard} from "@/pages/Leaderboard";
import {UserProfile} from "@/pages/UserProfile";
import {PlayerSearch} from "@/pages/PlayerSearch";

const queryClient = new QueryClient();

const router = createBrowserRouter([
    {
        element: <HomeLayout/>,
        children: [{path: "/", element: <HomePage/>}],
    },
    {
        element: <Layout/>,
        children: [
            {path: "/dashboard", element: <Dashboard/>},
            {path: "/servers", element: <ServerList/>},
            {path: "/servers/:name", element: <ServerDetail/>},
            {path: "/login", element: <LoginPage/>},
            {path: "/mypage", element: <MyPage/>},
            {path: "/leaderboard", element: <Leaderboard/>},
            {path: "/search", element: <PlayerSearch/>},
            {path: "/user/:name", element: <UserProfile/>},
            {path: "/bans", element: <BanList/>},
        ],
    },
]);

export default function App() {
    return (
        <QueryClientProvider client={queryClient}>
            <RouterProvider router={router}/>
        </QueryClientProvider>
    );
}
