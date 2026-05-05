package com.dango.common.api

import kotlinx.serialization.Serializable

@Serializable
enum class MilestoneType(
    val displayName: String,
    val reward: Long = 100,
) {
    USE_MONEY("/moneyコマンドを使った"),
    CREATE_SERVER("サーバーを作成した"),
    USE_YM_WEB("Webダッシュボードを使った"),
    USE_SHOP("ショップを使った"),
    VISIT_OTHER_SERVER("他人のサーバーに遊びに行った"),
    VISIT_MASTER("masterサーバーに遊びに行った"),
    LEVEL_MINING_10("採掘師レベル10到達"),
    LEVEL_MINING_50("採掘師レベル50到達"),
    LEVEL_MINING_100("採掘師レベル100到達"),
    LEVEL_MINING_150("採掘師レベル150到達"),
    LEVEL_CITIZEN_10("市民レベル10到達"),
    LEVEL_CITIZEN_50("市民レベル50到達"),
    LEVEL_CITIZEN_100("市民レベル100到達"),
    LEVEL_CITIZEN_150("市民レベル150到達"),
    LEVEL_MERCHANT_10("商人レベル10到達"),
    LEVEL_MERCHANT_50("商人レベル50到達"),
    LEVEL_MERCHANT_100("商人レベル100到達"),
    LEVEL_MERCHANT_150("商人レベル150到達"),
    LEVEL_BUILDER_10("建築家レベル10到達"),
    LEVEL_BUILDER_50("建築家レベル50到達"),
    LEVEL_BUILDER_100("建築家レベル100到達"),
    LEVEL_BUILDER_150("建築家レベル150到達"),
    LEVEL_SLAYER_10("討伐者レベル10到達"),
    LEVEL_SLAYER_50("討伐者レベル50到達"),
    LEVEL_SLAYER_100("討伐者レベル100到達"),
    LEVEL_SLAYER_150("討伐者レベル150到達"),
    VISIT_NETHER("ネザーに行った"),
    VISIT_END("エンドに行った"),
    KILL_WITHER("ウィザーを倒した"),
    KILL_ENDER_DRAGON("エンダードラゴンを倒した"),
    CREATE_FLAT("フラットワールドで遊んだ"),
    FIRST_LOGIN("初めてログインした"),
    KILL_ELDER_GUARDIAN("エルダーガーディアンを倒した"),
    KILL_WARDEN("ウォーデンを倒した"),
    MINE_DIAMOND("ダイヤモンドを採掘した"),
    MINE_ANCIENT_DEBRIS("古代の残骸を採掘した"),
    USE_PAY("他プレイヤーに送金した"),
    SET_TITLE("称号を設定した"),
    RANKUP("ランクアップした"),
    LIKE_SERVER("サーバーにいいねした"),
    RECEIVE_LIKE("自分のサーバーがいいねされた"),
    INVITE_PLAYER("プレイヤーを招待した"),
    ACCEPT_INVITATION("招待を受けた"),
    REDEEM_CODE("ボーナスコードを使った"),
    RANK_PREMIUM("PREMIUMランクに到達した"),
    RANK_VIP("VIPランクに到達した"),
    TOTAL_BLOCKS_1000("合計1,000ブロック採掘"),
    TOTAL_BLOCKS_10000("合計10,000ブロック採掘"),
    TOTAL_BLOCKS_50000("合計50,000ブロック採掘"),
    TOTAL_BLOCKS_200000("合計200,000ブロック採掘"),
    TOTAL_BLOCKS_1000000("合計1,000,000ブロック採掘"),
    TOTAL_KILLS_100("合計100体のMob討伐"),
    TOTAL_KILLS_1000("合計1,000体のMob討伐"),
    TOTAL_KILLS_5000("合計5,000体のMob討伐"),
    TOTAL_KILLS_20000("合計20,000体のMob討伐"),
    TOTAL_KILLS_100000("合計100,000体のMob討伐"),
    PLAYTIME_1H("合計1時間プレイ"),
    PLAYTIME_10H("合計10時間プレイ"),
    PLAYTIME_50H("合計50時間プレイ"),
    PLAYTIME_200H("合計200時間プレイ"),
}

@Serializable
data class AchieveMilestoneRequest(
    val playerUuid: String,
    val milestone: MilestoneType,
)

@Serializable
data class AchieveMilestoneResponse(
    val achieved: Boolean,
    val milestone: MilestoneType,
    val reward: Long,
)

@Serializable
data class MilestoneEntry(
    val milestone: MilestoneType,
    val displayName: String,
    val achieved: Boolean,
    val achievedAt: String? = null,
)

@Serializable
data class PlayerMilestonesResponse(
    val milestones: List<MilestoneEntry>,
    val achievedCount: Int,
    val totalCount: Int,
)
