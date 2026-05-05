import type {
  LeaderboardResponse,
  MemberListResponse,
  MyPageResponse,
  NetworkBanListResponse,
  PublicProfileResponse,
  ServerBanListResponse,
  ServerListResponse,
  ServerResponse,
  StaticServerListResponse,
  TransactionHistoryResponse,
  TransferResponse,
} from "@/types/api";

const PUBLIC_API = "/api/public";
const WEB_API = "/api/web";

async function extractErrorMessage(res: Response): Promise<string> {
  try {
    const body = await res.json();
    if (body?.message) return body.message;
  } catch { /* JSONパース失敗 → フォールバック */
  }
  return `${res.status} ${res.statusText}`;
}

async function fetchJson<T>(url: string): Promise<T> {
  const res = await fetch(url);
  if (!res.ok) {
    throw new Error(await extractErrorMessage(res));
  }
  return res.json();
}

async function fetchAuthJson<T>(url: string): Promise<T> {
  const token = localStorage.getItem("token");
  const res = await fetch(url, {
    headers: token ? {Authorization: `Bearer ${token}`} : {},
  });
  if (!res.ok) {
    if (res.status === 401) {
      localStorage.removeItem("token");
      localStorage.removeItem("playerName");
      window.dispatchEvent(new Event("auth-change"));
    }
    throw new Error(await extractErrorMessage(res));
  }
  return res.json();
}

async function postAuthJson<T>(url: string, body: unknown): Promise<T> {
  const token = localStorage.getItem("token");
  const res = await fetch(url, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      ...(token ? {Authorization: `Bearer ${token}`} : {}),
    },
    body: JSON.stringify(body),
  });
  if (!res.ok) {
    if (res.status === 401) {
      localStorage.removeItem("token");
      localStorage.removeItem("playerName");
      window.dispatchEvent(new Event("auth-change"));
    }
    throw new Error(await extractErrorMessage(res));
  }
  return res.json();
}

export async function verifyCode(code: string): Promise<{ token: string; playerUuid: string; playerName: string }> {
  const res = await fetch("/api/auth/verify-code", {
    method: "POST",
    headers: {"Content-Type": "application/json"},
    body: JSON.stringify({code}),
  });
  if (!res.ok) {
    if (res.status === 401) {
      throw new Error("無効または期限切れのコードです。");
    }
    throw new Error(await extractErrorMessage(res));
  }
  return res.json();
}

export function fetchServers(): Promise<ServerListResponse> {
  return fetchJson(`${PUBLIC_API}/servers`);
}

export function fetchStaticServers(): Promise<StaticServerListResponse> {
  return fetchJson(`${PUBLIC_API}/static-servers`);
}

export function fetchServer(name: string): Promise<ServerResponse> {
  return fetchJson(`${PUBLIC_API}/servers/${encodeURIComponent(name)}`);
}

export function fetchServerMembers(
    name: string
): Promise<MemberListResponse> {
  return fetchJson(`${PUBLIC_API}/servers/${encodeURIComponent(name)}/members`);
}

export function fetchPlayerProfile(name: string): Promise<PublicProfileResponse> {
  return fetchJson(`${PUBLIC_API}/players/${encodeURIComponent(name)}`);
}

export function fetchMyStats(): Promise<MyPageResponse> {
  return fetchAuthJson(`${WEB_API}/me/stats`);
}

export function fetchMyTransactions(limit = 20): Promise<TransactionHistoryResponse> {
  return fetchAuthJson(`${WEB_API}/me/transactions?limit=${limit}`);
}

export function transferMoney(toName: string, amount: number): Promise<TransferResponse> {
  return postAuthJson(`${WEB_API}/me/transfer`, {toName, amount});
}

export function fetchLeaderboard(
    category: string
): Promise<LeaderboardResponse> {
  return fetchJson(
      `${PUBLIC_API}/leaderboard/${encodeURIComponent(category)}`
  );
}

export function fetchNetworkBans(): Promise<NetworkBanListResponse> {
  return fetchJson(`${PUBLIC_API}/bans`);
}

export function fetchServerBans(serverName: string): Promise<ServerBanListResponse> {
  return fetchJson(`${PUBLIC_API}/bans/servers/${encodeURIComponent(serverName)}`);
}

export async function downloadWorldData(serverName: string): Promise<void> {
  const token = localStorage.getItem("token");
  const res = await fetch(
      `${WEB_API}/servers/${encodeURIComponent(serverName)}/world/download`,
      {
        headers: token ? {Authorization: `Bearer ${token}`} : {},
      }
  );
  if (!res.ok) {
    const body = await res.json().catch(() => null);
    const message =
        body?.message ??
        (res.status === 403
            ? "オーナーのみエクスポートできます"
            : res.status === 409
                ? "サーバーを停止してからエクスポートしてください"
                : `エラー: ${res.status}`);
    throw new Error(message);
  }
  const blob = await res.blob();
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = `${serverName}-world.zip`;
  document.body.appendChild(a);
  a.click();
  a.remove();
  URL.revokeObjectURL(url);
}
