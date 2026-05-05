package com.dango.manager.database

import com.dango.common.api.ShopItemResponse

class ShopRepository {
    private val items: List<ShopItemResponse> =
        listOf(
            ShopItemResponse(id = 1, itemId = "minecraft:coal", buyPrice = 10, sellPrice = 1, category = "ores"),
            ShopItemResponse(id = 2, itemId = "minecraft:iron_ingot", buyPrice = 30, sellPrice = 3, category = "ores"),
            ShopItemResponse(id = 3, itemId = "minecraft:gold_ingot", buyPrice = 80, sellPrice = 8, category = "ores"),
            ShopItemResponse(id = 4, itemId = "minecraft:diamond", buyPrice = null, sellPrice = 20, category = "ores"),
            ShopItemResponse(id = 5, itemId = "minecraft:emerald", buyPrice = null, sellPrice = 16, category = "ores"),
            ShopItemResponse(
                id = 6,
                itemId = "minecraft:lapis_lazuli",
                buyPrice = 20,
                sellPrice = 2,
                category = "ores",
            ),
            ShopItemResponse(id = 7, itemId = "minecraft:redstone", buyPrice = 15, sellPrice = 1, category = "ores"),
            ShopItemResponse(
                id = 8,
                itemId = "minecraft:copper_ingot",
                buyPrice = 20,
                sellPrice = 2,
                category = "ores",
            ),
            ShopItemResponse(id = 9, itemId = "minecraft:oak_log", buyPrice = 5, sellPrice = 1, category = "wood"),
            ShopItemResponse(id = 10, itemId = "minecraft:spruce_log", buyPrice = 5, sellPrice = 1, category = "wood"),
            ShopItemResponse(id = 11, itemId = "minecraft:birch_log", buyPrice = 5, sellPrice = 1, category = "wood"),
            ShopItemResponse(
                id = 12,
                itemId = "minecraft:cobblestone",
                buyPrice = 3,
                sellPrice = 1,
                category = "blocks",
            ),
            ShopItemResponse(id = 13, itemId = "minecraft:sand", buyPrice = 5, sellPrice = 1, category = "blocks"),
            ShopItemResponse(id = 14, itemId = "minecraft:gravel", buyPrice = 4, sellPrice = 1, category = "blocks"),
            ShopItemResponse(id = 15, itemId = "minecraft:glass", buyPrice = 8, sellPrice = 1, category = "blocks"),
            ShopItemResponse(id = 16, itemId = "minecraft:bread", buyPrice = 30, sellPrice = 3, category = "food"),
            ShopItemResponse(
                id = 17,
                itemId = "minecraft:iron_pickaxe",
                buyPrice = 150,
                sellPrice = null,
                category = "tools",
            ),
        )

    fun listItems(category: String? = null): List<ShopItemResponse> =
        if (category != null) items.filter { it.category == category } else items

    fun findByItemId(itemId: String): ShopItemResponse? = items.find { it.itemId == itemId }
}
