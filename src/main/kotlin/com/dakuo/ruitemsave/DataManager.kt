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
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object DataManager {

    private val groupCache: MutableSet<String> = ConcurrentHashMap.newKeySet()
    
    // 物品缓存, key为"group:name", value为物品和时间
    private val itemCache = ConcurrentHashMap<String, Pair<ItemStack, Long>>()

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
            val time = rs.getTimestamp("add_time").time
            itemCache[getCacheKey(group, name)] = item to time
        })
        info("成功加载 "+itemCache.size+" 个物品")
    }

    private fun getCacheKey(group: String, name: String) = "$group $name"

    private fun validateKey(group: String, name: String) {
        require(group.isNotBlank() && !group.contains(' ')) { "组名不能为空或包含空格" }
        require(name.isNotBlank() && !name.contains(' ')) { "物品名不能为空或包含空格" }
    }

    fun saveItem(group: String, key: String, item: ItemStack): ItemStack {
        validateKey(group, key)
        val byteArray = item.serializeToByteArray()
        val currentTime = System.currentTimeMillis()
        table.transaction {
            val updated = update(
                mapOf("item_data" to byteArray),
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
            }
        }
        // 更新缓存
        itemCache[getCacheKey(group, key)] = item to currentTime
        return item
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
            val time = rs.getTimestamp("add_time").time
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
        if (table.select("COUNT(*)", "group_name = ?", { rs ->
                rs.getInt(1)
            }, group).firstOrNull() == 0) {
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
        } else {
            itemCache.keys.toList()
        }
    }

    // 获取所有组名
    fun getGroups(): Set<String> = groupCache.toSet()

}