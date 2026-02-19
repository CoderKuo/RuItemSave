package com.dakuo.ruitemsave.cmd

import com.dakuo.ruitemsave.DataManager
import com.dakuo.ruitemsave.RuItemSave
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import taboolib.common.platform.ProxyPlayer
import taboolib.library.xseries.XSound
import taboolib.module.chat.Components
import taboolib.module.chat.colored
import taboolib.module.nms.getName
import taboolib.platform.BukkitPlugin
import taboolib.platform.util.deserializeToItemStack
import taboolib.platform.util.hoverItem
import taboolib.platform.util.serializeToByteArray
import java.io.File
import java.util.Base64

object CmdUtils {

    fun playSound(player: Player, sound: XSound) {
        if (RuItemSave.isSoundEnabled()) sound.play(player)
    }

    fun showItemList(sender: ProxyPlayer, items: Map<String, Pair<ItemStack, Long>>, page: Int = 1) {
        if (items.isEmpty()) {
            sender.sendMessage("§c没有找到任何物品")
            playSound(sender.cast<Player>(), XSound.BLOCK_NOTE_BLOCK_HAT)
            return
        }

        val sortedItems = items.entries.sortedByDescending { it.value.second }
        val pageSize = RuItemSave.getPageSize()
        val totalPages = (sortedItems.size + pageSize - 1) / pageSize

        if (page < 1 || page > totalPages) {
            sender.sendMessage("§c无效的页码,总页数: $totalPages")
            playSound(sender.cast<Player>(), XSound.BLOCK_NOTE_BLOCK_HAT)
            return
        }

        val start = (page - 1) * pageSize
        val end = minOf(start + pageSize, sortedItems.size)
        val pageItems = sortedItems.subList(start, end)

        sender.sendMessage("§7§m------------------------------§f§l[§a§l物品列表§f§l]§7§m-------------------------------")
        val componentText = Components.empty()

        pageItems.forEach { entry ->
            val name = entry.key
            val (item, time) = entry.value
            val groupAndName = name.split(" ")
            val date = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(java.util.Date(time))
            componentText.append("§7- §f$name §8—— §e${item.getName()} §8(§7$date§8)".colored()).hoverItem(item)
                .clickRunCommand("/is get ${groupAndName[0]} ${groupAndName[1]} 1 true")
                .append(" [§c✘§f]").hoverText("§7点击删除").clickRunCommand("/is del ${groupAndName[0]} ${groupAndName[1]}")
                .newLine()
        }

        componentText.apply {
            if (page > 1) {
                append("§a[上一页]").hoverText("§7点击上一页").clickRunCommand("/is list page ${page-1}")
            }
            append(" §8| §7第 §f$page §7页 §8| §7共 §f$totalPages §7页 §8| ")
            if (page < totalPages) {
                append("§a[下一页]").hoverText("§7点击下一页").clickRunCommand("/is list page ${page+1}")
            }
            append(" §8| §7共 §f${sortedItems.size} §7个物品")
        }

        componentText.sendTo(sender)
        sender.sendMessage("§7§m-------------------------------------------------------------------------")
    }

    fun doExport(items: Map<String, Pair<ItemStack, Long>>, groupName: String? = null): String {
        val dir = File(BukkitPlugin.getInstance().dataFolder, "export")
        dir.mkdirs()
        val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss").format(java.util.Date())
        val prefix = groupName ?: "all"
        val fileName = "${prefix}_$timestamp.yml"
        val file = File(dir, fileName)

        val yaml = YamlConfiguration()
        var index = 0
        items.forEach { (key, pair) ->
            val (item, time) = pair
            val groupAndName = key.split(" ")
            yaml.set("items.$index.group", groupAndName[0])
            yaml.set("items.$index.name", groupAndName[1])
            yaml.set("items.$index.material", item.type.name)
            yaml.set("items.$index.display", item.itemMeta?.displayName ?: "")
            yaml.set("items.$index.data", Base64.getEncoder().encodeToString(item.serializeToByteArray()))
            yaml.set("items.$index.time", time)
            index++
        }
        yaml.save(file)
        return fileName
    }

    fun doImport(fileName: String): Int {
        val file = File(BukkitPlugin.getInstance().dataFolder, "export/$fileName")
        if (!file.exists()) throw IllegalArgumentException("文件不存在: $fileName")

        val yaml = YamlConfiguration.loadConfiguration(file)
        val itemsSection = yaml.getConfigurationSection("items") ?: return 0
        var count = 0
        itemsSection.getKeys(false).forEach { index ->
            val group = yaml.getString("items.$index.group") ?: return@forEach
            val name = yaml.getString("items.$index.name") ?: return@forEach
            val data = yaml.getString("items.$index.data") ?: return@forEach
            val time = yaml.getLong("items.$index.time", System.currentTimeMillis())
            val bytes = Base64.getDecoder().decode(data)
            val item = bytes.deserializeToItemStack()
            DataManager.saveItem(group, name, item, time)
            count++
        }
        return count
    }
}
