package com.dakuo.ruitemsave

import com.dakuo.rulib.common.cmd.reload.Reload
import com.dakuo.rulib.common.database.Database
import com.dakuo.rulib.common.database.SQLTable
import org.bukkit.inventory.ItemStack
import taboolib.common.LifeCycle
import taboolib.common.platform.Awake
import taboolib.common.platform.function.info
import taboolib.common.platform.function.submit
import taboolib.platform.util.deserializeToItemStack
import taboolib.platform.util.serializeToByteArray
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object DataManager {

    private val groupCache: MutableSet<String> = ConcurrentHashMap.newKeySet()

    // 物品缓存, key为"group name", value为物品和时间
    private val itemCache = ConcurrentHashMap<String, Pair<ItemStack, Long>>()

    // 收藏缓存, key为玩家UUID, value为收藏的 "group name" 集合
    private val favorites = ConcurrentHashMap<UUID, MutableSet<String>>()

    private val table = Database.table("t_itemsave") {
        column("id") {
            type(SQLTable.Companion.ColumnType.Int)
            primaryKey()
            autoIncrement()
        }
        column("group_name") {
            type(SQLTable.Companion.ColumnType.VarChar(20))
        }
        column("item_name") {
            type(SQLTable.Companion.ColumnType.VarChar(30))
        }
        column("item_data") {
            type(SQLTable.Companion.ColumnType.Blob)
        }
        column("add_time"){
            type(SQLTable.Companion.ColumnType.DateTime)
        }
        index("udx_group_name_item_name", listOf("group_name", "item_name"), true)
    }

    @Awake(LifeCycle.ENABLE)
    @Reload
    fun init() {
        table.create()
        groupCache.clear()
        itemCache.clear()

        // 初始化组缓存
        table.select("DISTINCT group_name", null, { rs ->
            groupCache.add(rs.getString("group_name"))
        })

        // 初始化物品缓存
        table.select("group_name, item_name, item_data, add_time", "1=1 ORDER BY add_time DESC", { rs ->
            val group = rs.getString("group_name")
            val name = rs.getString("item_name")
            val item = rs.getBytes("item_data").deserializeToItemStack()
            val time = try {
                rs.getTimestamp("add_time").time
            } catch (_: Exception) {
                try { rs.getLong("add_time") } catch (_: Exception) { System.currentTimeMillis() }
            }
            itemCache[getCacheKey(group, name)] = item to time
        })
        info("成功加载 "+itemCache.size+" 个物品")
    }

    private fun getCacheKey(group: String, name: String) = "$group $name"

    private fun validateKey(group: String, name: String) {
        require(group.isNotBlank() && !group.contains(' ')) { "组名不能为空或包含空格" }
        require(name.isNotBlank() && !name.contains(' ')) { "物品名不能为空或包含空格" }
    }

    /**
     * 保存物品
     * @return Pair<ItemStack, Boolean> second=true 表示新物品, false 表示覆盖
     */
    fun saveItem(group: String, key: String, item: ItemStack, timestamp: Long? = null): Pair<ItemStack, Boolean> {
        validateKey(group, key)
        val byteArray = item.serializeToByteArray()
        val currentTime = timestamp ?: System.currentTimeMillis()
        var isNew = false
        table.transaction {
            val updated = update(
                mapOf("item_data" to byteArray, "add_time" to java.sql.Timestamp(currentTime)),
                "group_name = ? and item_name = ?",
                group, key
            )

            if (updated == 0) {
                insert(
                    mapOf(
                        "group_name" to group,
                        "item_name" to key,
                        "item_data" to byteArray,
                        "add_time" to java.sql.Timestamp(currentTime)
                    )
                )
                groupCache.add(group)
                isNew = true
            }
        }
        // 更新缓存
        itemCache[getCacheKey(group, key)] = item to currentTime
        return item to isNew
    }

    fun hasItem(group: String, key: String): Boolean {
        return itemCache.containsKey(getCacheKey(group, key))
    }

    fun getItem(group: String, key: String): ItemStack? {
        validateKey(group, key)
        // 先查缓存
        val cacheKey = getCacheKey(group, key)
        itemCache[cacheKey]?.let { (item, _) ->
            return item.clone()
        }

        // 查数据库
        return table.select("item_data, add_time", "group_name = ? and item_name = ?", { rs ->
            val item = rs.getBytes("item_data").deserializeToItemStack()
            val time = try {
                rs.getTimestamp("add_time").time
            } catch (_: Exception) {
                try { rs.getLong("add_time") } catch (_: Exception) { System.currentTimeMillis() }
            }
            // 加入缓存
            itemCache[cacheKey] = item to time
            item.clone()
        }, group, key).firstOrNull()
    }

    fun delItem(group: String, key: String) {
        validateKey(group, key)
        table.delete("group_name = ? and item_name = ?", group, key)
        // 删除缓存
        itemCache.remove(getCacheKey(group, key))
        // 检查组是否还有其他物品
        if (itemCache.keys.none { it.startsWith("$group ") }) {
            groupCache.remove(group)
        }
    }

    fun getItems(group: String? = null): Map<String, Pair<ItemStack, Long>> {
        return if (group != null) {
            itemCache.entries
                .filter { it.key.startsWith("$group ") }
                .associate { it.key to it.value }
        } else {
            itemCache.toMap()
        }
    }

    fun getItemKeys(group: String? = null): List<String> {
        return if (group != null) {
            itemCache.keys.filter { it.startsWith("$group ") }
                .map { it.removePrefix("$group ") }
        } else {
            itemCache.keys.toList()
        }
    }

    // 获取所有组名
    fun getGroups(): Set<String> = groupCache.toSet()

    // === F3: 重命名 ===
    fun renameItem(group: String, oldName: String, newName: String) {
        validateKey(group, newName)
        require(!itemCache.containsKey(getCacheKey(group, newName))) { "目标名称已存在" }
        table.update(mapOf("item_name" to newName), "group_name = ? and item_name = ?", group, oldName)
        val cacheKey = getCacheKey(group, oldName)
        val data = itemCache.remove(cacheKey) ?: return
        itemCache[getCacheKey(group, newName)] = data
    }

    // === F3: 移组 ===
    fun moveItem(oldGroup: String, name: String, newGroup: String) {
        validateKey(newGroup, name)
        require(!itemCache.containsKey(getCacheKey(newGroup, name))) { "目标组已存在同名物品" }
        table.update(mapOf("group_name" to newGroup), "group_name = ? and item_name = ?", oldGroup, name)
        val cacheKey = getCacheKey(oldGroup, name)
        val data = itemCache.remove(cacheKey) ?: return
        itemCache[getCacheKey(newGroup, name)] = data
        groupCache.add(newGroup)
        if (itemCache.keys.none { it.startsWith("$oldGroup ") }) {
            groupCache.remove(oldGroup)
        }
    }

    // === F5: 批量删除组 ===
    fun delGroup(group: String): Int {
        val keys = itemCache.keys.filter { it.startsWith("$group ") }
        if (keys.isEmpty()) return 0
        table.delete("group_name = ?", group)
        keys.forEach { itemCache.remove(it) }
        groupCache.remove(group)
        return keys.size
    }

    // === F4: 搜索增强 ===
    fun searchItems(keyword: String): Map<String, Pair<ItemStack, Long>> {
        return itemCache.entries.filter { (key, pair) ->
            val (item, _) = pair
            val itemName = item.itemMeta?.displayName ?: ""
            val lore = item.itemMeta?.lore?.joinToString(" ") ?: ""
            val material = item.type.name
            when {
                keyword.startsWith("material:") -> {
                    val search = keyword.substringAfter("material:")
                    material.contains(search, ignoreCase = true)
                }
                keyword.startsWith("lore:") -> {
                    val search = keyword.substringAfter("lore:")
                    lore.contains(search, ignoreCase = true)
                }
                else -> {
                    key.contains(keyword, ignoreCase = true) ||
                    itemName.contains(keyword, ignoreCase = true)
                }
            }
        }.associate { it.key to it.value }
    }

    // === F6: 收藏系统 ===
    fun addFavorite(playerId: UUID, group: String, name: String) {
        favorites.getOrPut(playerId) { ConcurrentHashMap.newKeySet() }.add(getCacheKey(group, name))
    }

    fun removeFavorite(playerId: UUID, group: String, name: String) {
        favorites[playerId]?.remove(getCacheKey(group, name))
    }

    fun isFavorite(playerId: UUID, group: String, name: String): Boolean {
        return favorites[playerId]?.contains(getCacheKey(group, name)) == true
    }

    fun getFavorites(playerId: UUID): Map<String, Pair<ItemStack, Long>> {
        val favKeys = favorites[playerId] ?: return emptyMap()
        return itemCache.entries
            .filter { it.key in favKeys }
            .associate { it.key to it.value }
    }
}
