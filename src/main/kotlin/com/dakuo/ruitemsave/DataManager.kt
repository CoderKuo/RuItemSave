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

    private val groupCache = mutableSetOf<String>()
    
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
        index("udx_group_name_item_name", "group_name, item_name", true)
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
            val time = rs.getLong("add_time")
            itemCache[getCacheKey(group, name)] = item to time
        })
        info("成功加载 "+itemCache.size+" 个物品")
    }

    private fun getCacheKey(group: String, name: String) = "$group $name"

    fun saveItem(group: String, key: String, item: ItemStack): ItemStack {
        val byteArray = item.serializeToByteArray()
        val currentTime = System.currentTimeMillis()
        table.workspace {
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
        // 先查缓存
        val cacheKey = getCacheKey(group, key)
        itemCache[cacheKey]?.let { (item, _) ->
            return item
        }
        
        // 查数据库
        return table.select("item_data, add_time", "group_name = ? and item_name = ?", { rs ->
            val item = rs.getBytes("item_data").deserializeToItemStack()
            val time = rs.getTimestamp("add_time").time
            // 加入缓存
            itemCache[cacheKey] = item to time
            item
        }, group, key).firstOrNull()
    }

    fun delItem(group: String, key: String) {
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
            // 先查缓存
            val cachedItems = itemCache.entries
                .filter { it.key.startsWith("$group ") }
                .associate { 
                    it.key to it.value
                }
            
            if (cachedItems.isNotEmpty()) {
                cachedItems
            } else {
                // 查数据库
                table.select("item_name, item_data, add_time", "group_name = ? ORDER BY add_time DESC", { rs ->
                    val name = rs.getString("item_name")
                    val item = rs.getBytes("item_data").deserializeToItemStack()
                    val time = rs.getTimestamp("add_time").time
                    // 加入缓存
                    itemCache[getCacheKey(group, name)] = item to time
                    name to (item to time)
                }, group).toMap()
            }
        } else {
            // 先查缓存
            val cachedItems = itemCache.entries
                .associate { it.key to it.value }
            
            if (cachedItems.isNotEmpty()) {
                cachedItems
            } else {
                // 查数据库
                table.select("group_name, item_name, item_data, add_time", "1=1 ORDER BY add_time DESC", { rs ->
                    val group = rs.getString("group_name")
                    val name = rs.getString("item_name")
                    val item = rs.getBytes("item_data").deserializeToItemStack()
                    val time = rs.getTimestamp("add_time").time
                    // 加入缓存
                    val cacheKey = getCacheKey(group, name)
                    itemCache[cacheKey] = item to time
                    cacheKey to (item to time)
                }).toMap()
            }
        }
    }

    // 获取所有组名
    fun getGroups(): Set<String> = groupCache.toSet()

}