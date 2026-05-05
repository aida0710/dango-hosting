export type ServerStatus = "CREATING" | "RUNNING" | "STOPPED" | "FAILED";
export type ServerTemplate = "VANILLA" | "SKYBLOCK" | "FLAT";
export type GameMode = "SURVIVAL" | "ADVENTURE" | "CREATIVE";
export type AccessMode = "PRIVATE" | "PUBLIC" | "PASSWORD";
export type Difficulty = "PEACEFUL" | "EASY" | "NORMAL" | "HARD";
export type ServerRole = "OWNER" | "ADMIN" | "MEMBER" | "GUEST";

export interface ServerResponse {
    id: number;
    name: string;
    ownerUuid: string;
    template: ServerTemplate;
    gamemode: GameMode;
    port: number;
    status: ServerStatus;
    maxPlayers: number;
    playerCount: number;
    accessMode: AccessMode;
    guestGamemode: GameMode;
    difficulty: Difficulty;
    ownerName: string | null;
    createdAt: string | null;
    lastActive: string | null;
    likeCount: number;
}

export interface ServerListResponse {
    servers: ServerResponse[];
    totalPlayers: number;
}

export interface StaticServerResponse {
    id: number;
    name: string;
    port: number;
    serverType: string;
    online?: boolean | null;
    onlinePlayers?: number | null;
    maxPlayers?: number | null;
}

export interface StaticServerListResponse {
    servers: StaticServerResponse[];
}

export interface MemberResponse {
    serverName: string;
    playerUuid: string;
    playerName: string;
    role: ServerRole;
    gamemodeOverride: GameMode | null;
}

export interface MemberListResponse {
    members: MemberResponse[];
}

// Level & Stats types
export type LevelType = "MINER" | "CITIZEN" | "MERCHANT" | "BUILDER" | "SLAYER";

export interface LevelInfo {
    type: LevelType;
    level: number;
    currentValue: number;
    nextLevelValue: number | null;
    displayName: string;
}

export interface PlayerStatsResponse {
    playerUuid: string;
    blocks: Record<string, number>;
    mobKills: Record<string, number>;
    blockPlaces: Record<string, number>;
    playtimeSeconds: number;
    playtimeByServer: Record<string, number>;
}

export interface PlayerResponse {
    uuid: string;
    name: string;
    balance: number;
    title: string | null;
}

export type MilestoneType =
    | "USE_MONEY"
    | "CREATE_SERVER"
    | "USE_YM_WEB"
    | "USE_SHOP"
    | "VISIT_OTHER_SERVER"
    | "VISIT_MASTER"
    | "LEVEL_MINING_10"
    | "LEVEL_CITIZEN_10"
    | "LEVEL_MERCHANT_10"
    | "LEVEL_BUILDER_10"
    | "LEVEL_SLAYER_10";

export interface MilestoneEntry {
    milestone: MilestoneType;
    displayName: string;
    achieved: boolean;
    achievedAt: string | null;
}

export interface PlayerMilestonesResponse {
    milestones: MilestoneEntry[];
    achievedCount: number;
    totalCount: number;
}

export interface PublicPlayerResponse {
    uuid: string;
    name: string;
    title: string | null;
    createdAt: string | null;
}

export interface PublicProfileResponse {
    player: PublicPlayerResponse;
    levels: LevelInfo[];
    stats: PlayerStatsResponse;
    milestones: PlayerMilestonesResponse | null;
}

export interface MyPageResponse {
    player: PlayerResponse;
    levels: LevelInfo[];
    stats: PlayerStatsResponse;
    milestones: PlayerMilestonesResponse | null;
}

export interface LeaderboardEntry {
    playerUuid: string;
    playerName: string;
    level: number;
    value: number;
}

export interface LeaderboardResponse {
    category: string;
    entries: LeaderboardEntry[];
}

export interface NetworkBanResponse {
    id: number;
    playerUuid: string;
    playerName: string;
    bannedBy: string;
    bannedByName?: string | null;
    reason: string;
    expiresAt: string | null;
    createdAt: string;
    active: boolean;
}

export interface NetworkBanListResponse {
    bans: NetworkBanResponse[];
}

export interface ServerBanResponse {
    id: number;
    serverName: string;
    playerUuid: string;
    playerName: string;
    bannedBy: string;
    reason: string;
    createdAt: string;
    active: boolean;
}

export interface ServerBanListResponse {
    bans: ServerBanResponse[];
}

export interface ToggleLikeResponse {
    liked: boolean;
    likeCount: number;
}

export interface TransactionHistoryEntry {
    id: number;
    amount: number;
    balanceAfter: number;
    reason: string;
    serverName: string | null;
    timestamp: string;
}

export interface TransactionHistoryResponse {
    transactions: TransactionHistoryEntry[];
}

export interface WebTransferRequest {
    toName: string;
    amount: number;
}

export interface TransferResponse {
    success: boolean;
    message: string;
    fromBalance?: number | null;
    toBalance?: number | null;
}
