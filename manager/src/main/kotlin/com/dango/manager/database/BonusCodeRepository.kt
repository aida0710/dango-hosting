package com.dango.manager.database

import com.dango.common.api.BonusItemResponse
import com.dango.common.api.RedeemCodeResponse
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import kotlin.time.Clock

data class BonusItem(
    val materialId: String,
    val amount: Int,
    val displayName: String? = null,
)

data class BonusCode(
    val currency: Long = 0,
    val items: List<BonusItem> = emptyList(),
)

class BonusCodeRepository(
    private val playerRepo: PlayerRepository = PlayerRepository(),
) {
    companion object {
        val BONUS_CODES =
            mapOf(
                "WELCOME2026" to
                    BonusCode(
                        currency = 1000,
                        items = listOf(BonusItem("DIAMOND", 5, "\u00A7b記念ダイヤモンド")),
                    ),
                "GRAND_OPEN" to
                    BonusCode(
                        currency = 5000,
                        items = listOf(BonusItem("NETHER_STAR", 1, "\u00A76グランドオープン記念スター")),
                    ),
            )
    }

    fun redeemCode(
        playerUuid: String,
        code: String,
    ): RedeemCodeResponse {
        val normalizedCode = code.uppercase()
        val bonusCode =
            BONUS_CODES[normalizedCode]
                ?: return RedeemCodeResponse(success = false, message = "無効なコードです")

        val alreadyRedeemed =
            CodeRedemptions
                .selectAll()
                .where { (CodeRedemptions.playerUuid eq playerUuid) and (CodeRedemptions.code eq normalizedCode) }
                .any()

        if (alreadyRedeemed) {
            return RedeemCodeResponse(success = false, message = "このコードは既に使用済みです")
        }

        CodeRedemptions.insert {
            it[CodeRedemptions.playerUuid] = playerUuid
            it[CodeRedemptions.code] = normalizedCode
            it[CodeRedemptions.redeemedAt] = Clock.System.now()
        }

        if (bonusCode.currency > 0) {
            playerRepo.updateBalance(playerUuid, bonusCode.currency, "bonus_code:$normalizedCode")
        }

        return RedeemCodeResponse(
            success = true,
            message = "コード「$normalizedCode」を引き換えました！",
            currency = bonusCode.currency,
            items = bonusCode.items.map { BonusItemResponse(it.materialId, it.amount, it.displayName) },
        )
    }
}
