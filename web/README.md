# Dango Web ダッシュボード
Manager API のフロントエンド。サーバ一覧・リーダーボード等の公開ページと、JWT 認証付きのマイページを提供する。
## 技術スタック

- **React 19** + **Vite 7** + **TypeScript 5.9**
- **React Router v7**(SPA ルーティング)
- **TanStack Query v5**(サーバ状態管理)
- **Tailwind CSS v4** + **shadcn/ui** + **Radix UI**
- **lucide-react**(アイコン)

## ディレクトリ構成

```
web/
├── src/
│   ├── api/          # Manager API クライアント
│   ├── components/   # 共通コンポーネント
│   │   ├── layout/   # Header / Layout / HomeLayout
│   │   ├── profile/  # マイページ用セクション(レベル / 統計 / マイルストーン)
│   │   └── ui/       # shadcn/ui の primitive(button, card, table 等)
│   ├── lib/          # format / labels / utils
│   ├── pages/        # ルートごとのページ
│   └── types/        # API レスポンス型定義
├── public/           # 静的アセット
├── nginx.conf        # 本番 nginx 設定(SPA fallback + API リバースプロキシ)
└── Dockerfile        # multi-stage build (Node ビルド → nginx 配信)
```

## ページ一覧

| パス               | 認証  | コンポーネント        | 内容                |
|------------------|-----|----------------|-------------------|
| `/`              | 不要  | `HomePage`     | トップページ            |
| `/dashboard`     | 不要  | `Dashboard`    | ダッシュボード概要         |
| `/servers`       | 不要  | `ServerList`   | サーバ一覧             |
| `/servers/:name` | 不要  | `ServerDetail` | サーバ詳細             |
| `/leaderboard`   | 不要  | `Leaderboard`  | リーダーボード(5 カテゴリ)   |
| `/search`        | 不要  | `PlayerSearch` | プレイヤー検索           |
| `/user/:name`    | 不要  | `UserProfile`  | プレイヤー公開プロフィール     |
| `/bans`          | 不要  | `BanList`      | BAN リスト           |
| `/login`         | 不要  | `LoginPage`    | 6 桁コード入力 → JWT 取得 |
| `/mypage`        | JWT | `MyPage`       | レベル進捗・統計・プレイ時間    |

本番ではドメイン直下(例: `https://example.com/`)で配信。サブパスで配信したい場合は `vite.config.ts` の `base` と
`App.tsx` の `basename`、`web/src/api/client.ts` の `PUBLIC_API` / `WEB_API` を揃えて変更してください。
## 開発

```bash
cd web
npm install
npm run dev   # http://localhost:5173/
```

開発サーバは `/api/*` を `http://localhost:8080/api/*` にプロキシします(`vite.config.ts` 参照)。Manager
をローカルで先に起動しておいてください:

```bash
# 別ターミナルで
cd .. && docker compose -f docker/docker-compose.yml up -d dango-postgres dango-manager
```

### 認証フロー

1. ゲーム内で `/dango web` を実行 → 6 桁ワンタイムコードがチャットに表示
2. ブラウザで `/login` を開いてコードを入力
3. Manager が JWT を発行(24 時間有効)→ `/mypage` 等の認証付きページにアクセス可

### コードスタイル

```bash
npm run lint      # ESLint チェック
npm run build     # 型チェック (tsc -b) + 本番ビルド
npm run preview   # ビルド成果物のローカル確認
```

## ビルド & 配信(本番)
`docker/docker-compose.yml` の `web` サービスがマルチステージビルドします:

1. Node イメージで `npm ci && npm run build`
2. nginx イメージにビルド成果物 + `nginx.conf` を載せる
3. ポート 3016 で配信(SPA fallback + `/api` → manager リバースプロキシ)

ホスト単独で動かす場合:

```bash
npm run build
# dist/ を任意の静的サーバにデプロイ。/api → manager(:8080) のリバースプロキシ必須
```

## 新しいページを追加する手順

1. `src/pages/MyNewPage.tsx` を作成
2. `src/App.tsx` の router 配列に `{ path: "/my-new-page", element: <MyNewPage/> }` を追加
3. 必要なら `src/components/layout/Header.tsx` にナビリンクを追加
4. API を叩く場合は `src/api/client.ts` に呼び出しを足し、TanStack Query で取得

## 参考

- Manager API のエンドポイント定義: `../manager/src/main/kotlin/com/dango/manager/routes/`
- 共有 DTO: `../common/src/main/kotlin/com/dango/common/api/`
- 認証実装: `../manager/src/main/kotlin/com/dango/manager/auth/`
