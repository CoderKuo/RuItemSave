package com.dakuo.ruitemsave.cmd

import com.dakuo.ruitemsave.DataManager
import com.dakuo.ruitemsave.OpLogger
import com.dakuo.ruitemsave.RuItemSave
import com.dakuo.ruitemsave.gui.ItemBrowser
import org.bukkit.entity.Player
import taboolib.common.platform.ProxyCommandSender
import taboolib.common.platform.ProxyPlayer
import taboolib.common.platform.command.*
import taboolib.platform.BukkitPlugin
import java.io.File

object CmdData {

    val gui = subCommand {
        dynamic("group", optional = true) {
            suggestUncheck { DataManager.getGroups().toList() }
            exec<ProxyPlayer> {
                ItemBrowser.open(sender.cast<Player>(), ctx.getOrNull("group"))
            }
        }
        exec<ProxyPlayer> {
            ItemBrowser.open(sender.cast<Player>())
        }
    }

    val list = subCommand {
        literal("group") {
            dynamic("组名", optional = true) {
                suggestUncheck { DataManager.getGroups().toList() }
                exec<ProxyPlayer> {
                    val items = DataManager.getItems(ctx["组名"])
                    CmdUtils.showItemList(sender, items)
                }
            }
        }

        literal("search") {
            dynamic("搜索词") {
                exec<ProxyPlayer> {
                    val items = DataManager.searchItems(args)
                    CmdUtils.showItemList(sender, items)
                }
            }
        }

        literal("page") {
            int("页数") {
                exec<ProxyPlayer> {
                    val items = DataManager.getItems()
                    CmdUtils.showItemList(sender, items, args.toInt())
                }
            }
        }

        exec<ProxyPlayer> {
            val items = DataManager.getItems()
            CmdUtils.showItemList(sender, items)
        }
    }

    val info = subCommand {
        exec<ProxyCommandSender> {
            val allItems = DataManager.getItems()
            val groups = DataManager.getGroups()
            val dbType = RuItemSave.config.getString("database.type") ?: "sqlite"

            val materialCount = mutableMapOf<String, Int>()
            allItems.values.forEach { (item, _) ->
                materialCount.merge(item.type.name, 1) { a, b -> a + b }
            }
            val topMaterials = materialCount.entries.sortedByDescending { it.value }.take(5)

            val groupStats = groups.sorted().map { group ->
                val count = allItems.keys.count { it.startsWith("$group ") }
                group to count
            }

            val exportDir = File(BukkitPlugin.getInstance().dataFolder, "export")
            val exportFiles = exportDir.listFiles()?.filter { it.extension == "yml" } ?: emptyList()

            val logDir = File(BukkitPlugin.getInstance().dataFolder, "logs")
            val logFiles = logDir.listFiles()?.filter { it.extension == "log" } ?: emptyList()

            sender.sendMessage("§7§m------------------------------§f§l[§a§l统计信息§f§l]§7§m-------------------------------")
            sender.sendMessage("§7 数据库类型: §f$dbType")
            sender.sendMessage("§7 物品总数: §f${allItems.size}")
            sender.sendMessage("§7 分组数量: §f${groups.size}")
            sender.sendMessage("")
            if (groupStats.isNotEmpty()) {
                sender.sendMessage("§7 各组物品数:")
                groupStats.forEach { (group, count) ->
                    sender.sendMessage("§7  - §f$group §8: §e$count")
                }
                sender.sendMessage("")
            }
            if (topMaterials.isNotEmpty()) {
                sender.sendMessage("§7 材质 Top5:")
                topMaterials.forEach { (material, count) ->
                    sender.sendMessage("§7  - §f$material §8: §e$count")
                }
                sender.sendMessage("")
            }
            sender.sendMessage("§7 导出文件: §f${exportFiles.size} 个")
            sender.sendMessage("§7 日志文件: §f${logFiles.size} 个")
            sender.sendMessage("§7§m-------------------------------------------------------------------------")
        }
    }

    val export = subCommand {
        literal("all") {
            exec<ProxyCommandSender> {
                val items = DataManager.getItems()
                if (items.isEmpty()) {
                    sender.sendMessage("§c没有可导出的物品")
                    return@exec
                }
                val fileName = CmdUtils.doExport(items)
                sender.sendMessage("§a已导出 ${items.size} 个物品到 export/$fileName")
                OpLogger.log(sender.name, "EXPORT", "all -> $fileName (${items.size} items)")
            }
        }
        dynamic("group") {
            suggestUncheck { DataManager.getGroups().toList() }
            exec<ProxyCommandSender> {
                val group = ctx["group"]
                val items = DataManager.getItems(group)
                if (items.isEmpty()) {
                    sender.sendMessage("§c组 $group 没有可导出的物品")
                    return@exec
                }
                val fileName = CmdUtils.doExport(items, group)
                sender.sendMessage("§a已导出组 $group 的 ${items.size} 个物品到 export/$fileName")
                OpLogger.log(sender.name, "EXPORT", "$group -> $fileName (${items.size} items)")
            }
        }
    }

    val importCmd = subCommand {
        dynamic("文件名") {
            suggestUncheck {
                val dir = File(BukkitPlugin.getInstance().dataFolder, "export")
                dir.listFiles()?.filter { it.extension == "yml" }?.map { it.name } ?: emptyList()
            }
            exec<ProxyCommandSender> {
                try {
                    val count = CmdUtils.doImport(ctx["文件名"])
                    sender.sendMessage("§a已导入 $count 个物品（同名物品已覆盖）")
                    OpLogger.log(sender.name, "IMPORT", "${ctx["文件名"]} ($count items)")
                } catch (e: Exception) {
                    sender.sendMessage("§c导入失败: ${e.message}")
                }
            }
        }
    }

    val migrate = subCommand {
        exec<ProxyCommandSender> {
            val items = DataManager.getItems()
            if (items.isEmpty()) {
                sender.sendMessage("§c没有可迁移的物品")
                return@exec
            }
            val fileName = CmdUtils.doExport(items)
            sender.sendMessage("§a数据已备份到 export/$fileName §7(${items.size} 个物品)")
            sender.sendMessage("§e请按以下步骤完成迁移:")
            sender.sendMessage("§7 1. 修改 config.yml 中的 database.type")
            sender.sendMessage("§7 2. 执行 §f/is reload")
            sender.sendMessage("§7 3. 执行 §f/is import $fileName")
            OpLogger.log(sender.name, "MIGRATE", "backup -> $fileName (${items.size} items)")
        }
    }
}
