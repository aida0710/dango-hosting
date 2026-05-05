package com.dango.manager.database

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ShopRepositoryTest {
    private val shopRepo = ShopRepository()

    @Test
    fun `listItems returns all items`() {
        val items = shopRepo.listItems()
        assertEquals(17, items.size)
    }

    @Test
    fun `listItems filters by category`() {
        val items = shopRepo.listItems(category = "wood")
        assertEquals(3, items.size)
    }

    @Test
    fun `findByItemId returns correct item`() {
        val item = shopRepo.findByItemId("minecraft:diamond")
        assertNotNull(item)
        assertNull(item.buyPrice)
        assertEquals(20L, item.sellPrice)
    }

    @Test
    fun `findByItemId returns null for unknown item`() {
        assertNull(shopRepo.findByItemId("minecraft:unknown"))
    }
}
