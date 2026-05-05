package com.dango.paper.gui

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.inventory.ItemStack

@Suppress("LargeClass")
class TutorialGui(
    private val guiManager: GuiManager,
    private val initialCategory: String? = null,
) : GuiPage(TITLE) {
    companion object {
        const val TITLE = "Dango チュートリアル"

        val CATEGORY_IDS = listOf("server", "economy", "rank", "social", "web", "other")

        private val DECORATION_PANE =
            ItemStack(Material.BLACK_STAINED_GLASS_PANE).apply {
                editMeta { meta ->
                    meta.displayName(Component.text(" "))
                }
            }

        private fun createItem(
            material: Material,
            name: String,
            vararg lore: String,
        ): ItemStack = MainMenuGui.createItem(material, name, *lore)

        private fun createItem(
            material: Material,
            name: String,
            nameColor: NamedTextColor,
            lore: List<String>,
        ): ItemStack {
            val item = ItemStack(material)
            item.editMeta { meta ->
                meta.displayName(
                    Component
                        .text(name, nameColor)
                        .decoration(TextDecoration.ITALIC, false)
                        .decorate(TextDecoration.BOLD),
                )
                if (lore.isNotEmpty()) {
                    meta.lore(
                        lore.map {
                            Component.text(it, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)
                        },
                    )
                }
            }
            return item
        }
    }

    private var currentCategory: String? = null

    override fun open(player: Player) {
        if (initialCategory != null && initialCategory in CATEGORY_IDS) {
            openCategory(player, initialCategory)
        } else {
            openMainPage(player)
        }
    }

    private fun openMainPage(player: Player) {
        currentCategory = null
        val inventory = Bukkit.createInventory(null, 54, Component.text(TITLE))

        // 上部装飾 (row 0: slots 0-8)
        for (i in 0..8) inventory.setItem(i, DECORATION_PANE)
        inventory.setItem(
            4,
            createItem(
                Material.BOOK,
                "Dango チュートリアル",
                NamedTextColor.GOLD,
                listOf(
                    "カテゴリを選んで",
                    "サーバーの遊び方を学ぼう！",
                ),
            ),
        )

        // カテゴリアイコン (row 2: slots 19-24)
        inventory.setItem(
            19,
            createItem(
                Material.COMPASS,
                "サーバー管理",
                "サーバーの作成・起動・設定",
                "テンプレートやワールドボーダーなど",
            ),
        )
        inventory.setItem(
            20,
            createItem(
                Material.GOLD_INGOT,
                "経済",
                "通貨の稼ぎ方・ショップの使い方",
                "送金やレベルアップボーナスなど",
            ),
        )
        inventory.setItem(
            21,
            createItem(
                Material.DIAMOND,
                "ランク・レベル",
                "ランクシステムと5種の専門レベル",
                "ランクアップ費用や報酬など",
            ),
        )
        inventory.setItem(
            22,
            createItem(
                Material.PLAYER_HEAD,
                "ソーシャル",
                "招待・メンバー管理・権限",
                "アクセスモードやBANなど",
            ),
        )
        inventory.setItem(
            23,
            createItem(
                Material.GLOBE_BANNER_PATTERN,
                "Webダッシュボード",
                "バックアップ・BANリスト",
                "レベルランキング・統計など",
            ),
        )
        inventory.setItem(
            24,
            createItem(
                Material.WRITABLE_BOOK,
                "その他",
                "称号・ロビー・コマンド一覧",
                "Tipsなど",
            ),
        )

        // 下部装飾 (row 5: slots 45-53)
        for (i in 45..53) inventory.setItem(i, DECORATION_PANE)

        player.openInventory(inventory)
        guiManager.registerPage(player, this)
    }

    private fun openCategory(
        player: Player,
        category: String,
    ) {
        currentCategory = category
        val inventory = Bukkit.createInventory(null, 54, Component.text(TITLE))

        when (category) {
            "server" -> fillServerCategory(inventory)
            "economy" -> fillEconomyCategory(inventory)
            "rank" -> fillRankCategory(inventory)
            "social" -> fillSocialCategory(inventory)
            "web" -> fillWebCategory(inventory)
            "other" -> fillOtherCategory(inventory)
        }

        // 戻るボタン (slot 45)
        inventory.setItem(45, createItem(Material.ARROW, "メニューに戻る", "カテゴリ選択に戻ります"))

        player.openInventory(inventory)
        guiManager.registerPage(player, this)
    }

    @Suppress("LongMethod")
    private fun fillServerCategory(inv: org.bukkit.inventory.Inventory) {
        inv.setItem(4, createItem(Material.COMPASS, "サーバー管理", NamedTextColor.GOLD, emptyList()))

        inv.setItem(
            10,
            createItem(
                Material.CRAFTING_TABLE,
                "サーバー作成",
                "/dango create でサーバーを作成",
                "GUIメニューからも作成可能",
                "FREEランク: 1台 / PREMIUM: 3台 / VIP: 5台",
            ),
        )
        inv.setItem(
            11,
            createItem(
                Material.GRASS_BLOCK,
                "テンプレート: VANILLA",
                "通常のバニラワールド",
                "デフォルトのサバイバル体験",
            ),
        )
        inv.setItem(
            12,
            createItem(
                Material.STONE,
                "テンプレート: FLAT",
                "フラットワールド",
                "建築やレッドストーンに最適",
            ),
        )
        inv.setItem(
            14,
            createItem(
                Material.LEVER,
                "起動 / 停止",
                "/dango start <名前> で起動",
                "/dango stop <名前> で停止",
                "GUIメニューからも操作可能",
            ),
        )
        inv.setItem(
            15,
            createItem(
                Material.TNT,
                "サーバー削除",
                "/dango delete <名前> で削除",
                "⚠ 削除は取り消せません！",
                "ワールドデータも完全に消去されます",
            ),
        )
        inv.setItem(
            16,
            createItem(
                Material.REDSTONE,
                "サーバー設定",
                "ゲームモード / アクセスモード",
                "/dango settings またはGUIから設定",
            ),
        )

        inv.setItem(
            19,
            createItem(
                Material.STRUCTURE_VOID,
                "ワールドボーダー",
                "デフォルト: 半径8000ブロック",
                "探索範囲の上限です",
            ),
        )
        inv.setItem(
            20,
            createItem(
                Material.CLOCK,
                "自動停止",
                "2時間誰もいないサーバーは",
                "自動的に停止されます",
                "再度 /dango start で起動できます",
            ),
        )
        inv.setItem(
            21,
            createItem(
                Material.NETHER_STAR,
                "GUIメニュー",
                "ホットバーのネザースターから",
                "全操作をGUIで行えます",
            ),
        )
    }

    @Suppress("LongMethod")
    private fun fillEconomyCategory(inv: org.bukkit.inventory.Inventory) {
        inv.setItem(4, createItem(Material.GOLD_INGOT, "経済", NamedTextColor.GOLD, emptyList()))

        inv.setItem(
            10,
            createItem(
                Material.DIAMOND_PICKAXE,
                "通貨の稼ぎ方",
                "ブロック採掘やMob討伐で",
                "通貨を獲得できます",
                "※採掘・討伐はサバイバルモードのみ",
            ),
        )
        inv.setItem(
            11,
            createItem(
                Material.IRON_ORE,
                "ブロック報酬",
                "石系: 0.1通貨 / 鉄鉱石: 1通貨",
                "金鉱石: 2通貨 / ダイヤ鉱石: 5通貨",
                "エメラルド鉱石: 3通貨 など",
            ),
        )
        inv.setItem(
            12,
            createItem(
                Material.DIAMOND_SWORD,
                "Mob討伐報酬",
                "ゾンビ/スケルトン: 2通貨",
                "クリーパー: 3通貨",
                "エンダーマン: 5通貨 など",
            ),
        )
        inv.setItem(
            13,
            createItem(
                Material.CHEST,
                "ショップの使い方",
                "/shop でショップGUIを開く",
                "左クリック: 購入",
                "右クリック: 売却",
            ),
        )
        inv.setItem(
            14,
            createItem(
                Material.EMERALD,
                "送金",
                "/money pay <プレイヤー名> <金額>",
                "例: /money pay Steve 500",
                "→ Steveに500通貨を送金",
            ),
        )
        inv.setItem(
            15,
            createItem(
                Material.EXPERIENCE_BOTTLE,
                "レベルアップボーナス",
                "レベルアップ時に報酬獲得",
                "報酬 = レベル × 500 通貨",
                "5種のレベルそれぞれに適用",
            ),
        )
        inv.setItem(
            16,
            createItem(
                Material.GOLD_BLOCK,
                "所持金確認",
                "/money で現在の所持金を表示",
                "GUIメニューでも確認可能",
            ),
        )

        inv.setItem(
            19,
            createItem(
                Material.LIGHT,
                "💡 Tips",
                "レベルが高いほどボーナスも増加",
                "複数の稼ぎ方を組み合わせよう",
                "ショップで不要アイテムを売却も可能",
            ),
        )
    }

    @Suppress("LongMethod")
    private fun fillRankCategory(inv: org.bukkit.inventory.Inventory) {
        inv.setItem(4, createItem(Material.DIAMOND, "ランク・レベル", NamedTextColor.GOLD, emptyList()))

        inv.setItem(
            10,
            createItem(
                Material.IRON_INGOT,
                "ランク: FREE",
                "初期ランク",
                "サーバー作成: 1台まで",
            ),
        )
        inv.setItem(
            11,
            createItem(
                Material.GOLD_INGOT,
                "ランク: PREMIUM",
                "費用: 5,000通貨",
                "サーバー作成: 3台まで",
                "/rankup でアップグレード",
            ),
        )
        inv.setItem(
            12,
            createItem(
                Material.DIAMOND,
                "ランク: VIP",
                "費用: 20,000通貨",
                "サーバー作成: 5台まで",
                "/rankup でアップグレード",
            ),
        )

        inv.setItem(
            19,
            createItem(
                Material.DIAMOND_PICKAXE,
                "採掘師レベル",
                "ブロックを採掘して経験値を獲得",
                "石系・鉱石を掘ると上昇",
                "※サバイバルモードのみ計測",
            ),
        )
        inv.setItem(
            20,
            createItem(
                Material.CLOCK,
                "市民レベル",
                "サーバーでのプレイ時間で上昇",
                "遊ぶだけでレベルアップ",
                "長く遊ぶほどお得",
            ),
        )
        inv.setItem(
            21,
            createItem(
                Material.EMERALD,
                "商人レベル",
                "ショップでの取引で上昇",
                "購入・売却どちらでもカウント",
                "経済活動を活発に！",
            ),
        )
        inv.setItem(
            22,
            createItem(
                Material.BRICKS,
                "建築家レベル",
                "ブロックを設置して経験値を獲得",
                "建築するほどレベルアップ",
                "クリエイティブな活動を評価",
            ),
        )
        inv.setItem(
            23,
            createItem(
                Material.DIAMOND_SWORD,
                "討伐者レベル",
                "Mobを倒して経験値を獲得",
                "強い敵ほど経験値が多い",
                "※サバイバルモードのみ計測",
            ),
        )

        inv.setItem(
            25,
            createItem(
                Material.EXPERIENCE_BOTTLE,
                "レベルアップ報酬",
                "報酬 = レベル × 500 通貨",
                "例: Lv.5到達 → 2,500通貨獲得",
                "全5種のレベルそれぞれに適用",
            ),
        )
    }

    private fun fillSocialCategory(inv: org.bukkit.inventory.Inventory) {
        inv.setItem(4, createItem(Material.PLAYER_HEAD, "ソーシャル", NamedTextColor.GOLD, emptyList()))

        inv.setItem(
            10,
            createItem(
                Material.WRITABLE_BOOK,
                "招待方法",
                "/dango invite <プレイヤー名>",
                "自分のサーバーに招待を送信",
                "招待された側はGUIから承認",
            ),
        )
        inv.setItem(
            11,
            createItem(
                Material.PLAYER_HEAD,
                "メンバー管理",
                "/dango members でメンバー一覧",
                "GUIからロール変更・キック可能",
                "OWNER/ADMINのみ操作可能",
            ),
        )
        inv.setItem(
            12,
            createItem(
                Material.IRON_CHESTPLATE,
                "権限ロール",
                "OWNER: 全権限（サーバー作成者）",
                "ADMIN: サーバー管理可能",
                "MEMBER: サーバーへの参加のみ",
            ),
        )
        inv.setItem(
            13,
            createItem(
                Material.OAK_DOOR,
                "アクセスモード",
                "PRIVATE: 招待されたメンバーのみ",
                "PUBLIC: 誰でも参加可能",
                "PASSWORD: パスワード制（未実装）",
            ),
        )
        inv.setItem(
            14,
            createItem(
                Material.BARRIER,
                "BAN",
                "サーバーBANとネットワークBANの2種",
                "サーバーBAN: 特定サーバーへの参加禁止",
                "ネットワークBAN: サーバー全体から追放",
            ),
        )
    }

    private fun fillWebCategory(inv: org.bukkit.inventory.Inventory) {
        inv.setItem(4, createItem(Material.GLOBE_BANNER_PATTERN, "Webダッシュボード", NamedTextColor.GOLD, emptyList()))

        inv.setItem(
            10,
            createItem(
                Material.OAK_SIGN,
                "ログイン方法",
                "1. ゲーム内で /dango web を実行",
                "2. 6桁のコードが発行される",
                "3. WebサイトのログインページでURLとコードを入力",
                "コードは5分で期限切れになります",
            ),
        )
        inv.setItem(
            11,
            createItem(
                Material.CHEST,
                "ワールドバックアップ",
                "サーバー詳細ページからダウンロード可能",
                "ワールドデータをZIPファイルで保存",
                "サーバー停止中にオーナーのみ利用可能",
                "定期的にバックアップを取ろう！",
            ),
        )
        inv.setItem(
            12,
            createItem(
                Material.BARRIER,
                "BANリスト",
                "ネットワークBANの一覧を閲覧可能",
                "サーバー詳細ページでは",
                "サーバーごとのBANリストも確認できます",
            ),
        )
        inv.setItem(
            13,
            createItem(
                Material.DIAMOND_SWORD,
                "レベルランキング",
                "5種のレベルカテゴリ別ランキング",
                "採掘師/市民/商人/建築家/討伐者",
                "自分の順位を確認しよう！",
            ),
        )
        inv.setItem(
            14,
            createItem(
                Material.COMPASS,
                "サーバー一覧",
                "全サーバーの状態をWeb上で確認",
                "オンライン人数やサーバー情報を閲覧",
                "サーバー詳細ページでメンバーも確認可能",
            ),
        )
        inv.setItem(
            15,
            createItem(
                Material.PLAYER_HEAD,
                "マイページ",
                "自分のレベル進捗を確認",
                "統計情報（採掘数・討伐数など）",
                "プレイ時間の記録",
            ),
        )
        inv.setItem(
            16,
            createItem(
                Material.EXPERIENCE_BOTTLE,
                "統計・実績",
                "ブロック採掘数・Mob討伐数",
                "ブロック設置数・プレイ時間",
                "カテゴリ別の詳細データ",
            ),
        )
    }

    private fun fillOtherCategory(inv: org.bukkit.inventory.Inventory) {
        inv.setItem(4, createItem(Material.WRITABLE_BOOK, "その他", NamedTextColor.GOLD, emptyList()))

        inv.setItem(
            10,
            createItem(
                Material.NAME_TAG,
                "称号",
                "/title <称号> で設定（最大8文字）",
                "/title clear で削除",
                "費用: 500通貨/変更",
                "例: /title 冒険者",
            ),
        )
        inv.setItem(
            11,
            createItem(
                Material.RED_BED,
                "ロビー",
                "/lobby でいつでもロビーに戻れます",
                "ロビーから各サーバーへ接続可能",
            ),
        )
        inv.setItem(
            12,
            createItem(
                Material.PAPER,
                "コマンド早見表",
                "/dango create/start/stop/delete",
                "/dango invite/members/settings",
                "/money /money pay /shop /rank /rankup",
                "/title /lobby /dango web /tutorial",
            ),
        )
        inv.setItem(
            13,
            createItem(
                Material.LIGHT,
                "Tips集",
                "ネザースターでGUIメニューを開こう",
                "サーバーは2時間放置で自動停止",
                "削除は取り消せないので注意！",
                "複数の稼ぎ方を組み合わせよう",
            ),
        )
    }

    override fun onClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        val slot = event.rawSlot

        if (currentCategory == null) {
            // メインページ: カテゴリ選択
            val categoryIndex =
                when (slot) {
                    19 -> 0 // server
                    20 -> 1 // economy
                    21 -> 2 // rank
                    22 -> 3 // social
                    23 -> 4 // web
                    24 -> 5 // other
                    else -> return
                }
            player.closeInventory()
            openCategory(player, CATEGORY_IDS[categoryIndex])
        } else {
            // カテゴリページ: 戻るボタン
            if (slot == 45) {
                player.closeInventory()
                openMainPage(player)
            }
        }
    }
}
