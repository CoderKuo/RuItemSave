package com.dakuo.ruitemsave.cmd

import com.dakuo.ruitemsave.DataManager
import com.dakuo.ruitemsave.OpLogger
import com.dakuo.ruitemsave.RuItemSave
import org.bukkit.entity.Player
import taboolib.common.platform.ProxyCommandSender
import taboolib.common.platform.ProxyPlayer
import taboolib.common.platform.command.*
import taboolib.common.platform.function.getProxyPlayer
import taboolib.library.xseries.XSound
import taboolib.module.chat.Components
import taboolib.platform.util.giveItem
import taboolib.platform.util.hoverItem
import taboolib.platform.util.isAir

object CmdItem {

    val save = subCommand {
        literal("confirm") {
            dynamic("group") {
                dynamic("name") {
                    exec<ProxyPlayer> {
                        val item = sender.cast<Player>().inventory.itemInMainHand
                        if (item.isAir()) {
                            sender.sendMessage(RuItemSave.msg("no-item"))
                            return@exec
                        }
                        val (savedItem, _) = DataManager.saveItem(ctx["group"], ctx["name"], item)
                        val msg = RuItemSave.msg("save-overwrite", "group" to ctx["group"], "name" to ctx["name"])
                        Components.empty().append(msg).hoverItem(savedItem).sendTo(sender)
                        CmdUtils.playSound(sender.cast<Player>(), XSound.BLOCK_NOTE_BLOCK_PLING)
                        OpLogger.log(sender.name, "SAVE", "${ctx["group"]} ${ctx["name"]} (overwrite)")
                    }
                }
            }
        }
        literal("cancel") {
            exec<ProxyPlayer> {
                sender.sendMessage(RuItemSave.msg("save-cancel"))
                CmdUtils.playSound(sender.cast<Player>(), XSound.UI_BUTTON_CLICK)
            }
        }
        dynamic("group") {
            suggestUncheck { DataManager.getGroups().toList() }
            dynamic("name") {
                suggestUncheck { DataManager.getItemKeys(ctx["group"]) }
                exec<ProxyPlayer> {
                    val item = sender.cast<Player>().inventory.itemInMainHand
                    if (item.isAir()) {
                        sender.sendMessage(RuItemSave.msg("no-item"))
                        return@exec
                    }
                    val group = ctx["group"]
                    val name = ctx["name"]
                    if (DataManager.hasItem(group, name)) {
                        val component = Components.empty()
                            .append(RuItemSave.msg("save-confirm", "group" to group, "name" to name))
                            .append(" §a[确认覆盖]").hoverText("§7点击确认覆盖保存").clickRunCommand("/is save confirm $group $name")
                            .append(" §c[取消]").hoverText("§7点击取消保存").clickRunCommand("/is save cancel")
                        component.sendTo(sender)
                        CmdUtils.playSound(sender.cast<Player>(), XSound.UI_BUTTON_CLICK)
                    } else {
                        val (savedItem, _) = DataManager.saveItem(group, name, item)
                        val msg = RuItemSave.msg("save-new", "group" to group, "name" to name)
                        Components.empty().append(msg).hoverItem(savedItem).sendTo(sender)
                        CmdUtils.playSound(sender.cast<Player>(), XSound.ENTITY_EXPERIENCE_ORB_PICKUP)
                        OpLogger.log(sender.name, "SAVE", "$group $name (new)")
                    }
                }
            }
        }
    }

    val get = subCommand {
        dynamic("group") {
            suggestUncheck { DataManager.getGroups().toList() }
            dynamic("name") {
                suggestUncheck { DataManager.getItemKeys(ctx["group"]) }
                exec<ProxyPlayer> {
                    try {
                        val item = DataManager.getItem(ctx["group"], ctx["name"])
                        if (item != null) {
                            val player = sender.cast<Player>()
                            val emptySlots = player.inventory.storageContents.count { it == null || it.isAir() }
                            player.giveItem(item)
                            if (emptySlots == 0) {
                                sender.sendMessage(RuItemSave.msg("inventory-full"))
                            } else {
                                sender.sendMessage(RuItemSave.msg("get-success"))
                            }
                            CmdUtils.playSound(player, XSound.ENTITY_ITEM_PICKUP)
                            OpLogger.log(sender.name, "GET", "${ctx["group"]} ${ctx["name"]}")
                        } else {
                            sender.sendMessage(RuItemSave.msg("get-not-found"))
                            CmdUtils.playSound(sender.cast<Player>(), XSound.BLOCK_NOTE_BLOCK_HAT)
                        }
                    } catch (e: IllegalArgumentException) {
                        sender.sendMessage("§c${e.message}")
                    }
                }

                int("数量") {
                    exec<ProxyPlayer> {
                        try {
                            val item = DataManager.getItem(ctx["group"], ctx["name"])
                            if (item != null) {
                                sender.cast<Player>().giveItem(item, args.toInt())
                                sender.sendMessage(RuItemSave.msg("get-success"))
                                CmdUtils.playSound(sender.cast<Player>(), XSound.ENTITY_ITEM_PICKUP)
                                OpLogger.log(sender.name, "GET", "${ctx["group"]} ${ctx["name"]} x$args")
                            } else {
                                sender.sendMessage(RuItemSave.msg("get-not-found"))
                                CmdUtils.playSound(sender.cast<Player>(), XSound.BLOCK_NOTE_BLOCK_HAT)
                            }
                        } catch (e: IllegalArgumentException) {
                            sender.sendMessage("§c${e.message}")
                        }
                    }
                    bool("是否静默发送") {
                        exec<ProxyPlayer> {
                            try {
                                val item = DataManager.getItem(ctx["group"], ctx["name"])
                                if (item != null) {
                                    sender.cast<Player>().giveItem(item, ctx["数量"].toInt())
                                    OpLogger.log(sender.name, "GET", "${ctx["group"]} ${ctx["name"]} x${ctx["数量"]} (silent)")
                                } else {
                                    sender.sendMessage(RuItemSave.msg("get-not-found"))
                                }
                            } catch (e: IllegalArgumentException) {
                                sender.sendMessage("§c${e.message}")
                            }
                        }
                    }
                }
            }
        }
    }

    val del = subCommand {
        literal("group") {
            dynamic("组名") {
                suggestUncheck { DataManager.getGroups().toList() }
                exec<ProxyPlayer> {
                    val count = DataManager.delGroup(ctx["组名"])
                    sender.sendMessage(RuItemSave.msg("batch-del-success", "group" to ctx["组名"], "count" to count))
                    CmdUtils.playSound(sender.cast<Player>(), XSound.ENTITY_ITEM_BREAK)
                    OpLogger.log(sender.name, "DELETE_GROUP", "${ctx["组名"]} ($count items)")
                }
            }
        }
        literal("cancel") {
            exec<ProxyPlayer> {
                sender.sendMessage(RuItemSave.msg("del-undo"))
                CmdUtils.playSound(sender.cast<Player>(), XSound.UI_BUTTON_CLICK)
            }
        }
        literal("confirm") {
            dynamic("group") {
                dynamic("name") {
                    exec<ProxyPlayer> {
                        DataManager.delItem(ctx["group"], ctx["name"])
                        sender.sendMessage(RuItemSave.msg("del-success"))
                        CmdUtils.playSound(sender.cast<Player>(), XSound.ENTITY_ITEM_BREAK)
                        OpLogger.log(sender.name, "DELETE", "${ctx["group"]} ${ctx["name"]}")
                    }
                }
            }
        }
        dynamic("group") {
            suggestUncheck { DataManager.getGroups().toList() }
            dynamic("name") {
                suggestUncheck { DataManager.getItemKeys(ctx["group"]) }
                exec<ProxyPlayer> {
                    val group = ctx["group"]
                    val name = ctx["name"]
                    val item = DataManager.getItem(group, name)
                    if (item == null) {
                        sender.sendMessage(RuItemSave.msg("get-not-found"))
                        return@exec
                    }
                    val component = Components.empty()
                        .append(RuItemSave.msg("del-confirm", "group" to group, "name" to name))
                        .append(" §a[确认]").hoverText("§7点击确认删除").clickRunCommand("/is del confirm $group $name")
                        .append(" §c[取消]").hoverText("§7点击取消删除").clickRunCommand("/is del cancel")
                    component.sendTo(sender)
                    CmdUtils.playSound(sender.cast<Player>(), XSound.UI_BUTTON_CLICK)
                }
            }
        }
    }

    val rename = subCommand {
        dynamic("group") {
            suggestUncheck { DataManager.getGroups().toList() }
            dynamic("oldName") {
                suggestUncheck { DataManager.getItemKeys(ctx["group"]) }
                dynamic("newName") {
                    exec<ProxyPlayer> {
                        try {
                            DataManager.renameItem(ctx["group"], ctx["oldName"], ctx["newName"])
                            sender.sendMessage(RuItemSave.msg("rename-success", "old" to ctx["oldName"], "new" to ctx["newName"]))
                            CmdUtils.playSound(sender.cast<Player>(), XSound.UI_BUTTON_CLICK)
                            OpLogger.log(sender.name, "RENAME", "${ctx["group"]} ${ctx["oldName"]} -> ${ctx["newName"]}")
                        } catch (e: IllegalArgumentException) {
                            sender.sendMessage("§c${e.message}")
                        }
                    }
                }
            }
        }
    }

    val move = subCommand {
        dynamic("oldGroup") {
            suggestUncheck { DataManager.getGroups().toList() }
            dynamic("name") {
                suggestUncheck { DataManager.getItemKeys(ctx["oldGroup"]) }
                dynamic("newGroup") {
                    suggestUncheck { DataManager.getGroups().toList() }
                    exec<ProxyPlayer> {
                        try {
                            DataManager.moveItem(ctx["oldGroup"], ctx["name"], ctx["newGroup"])
                            sender.sendMessage(RuItemSave.msg("move-success", "oldGroup" to ctx["oldGroup"], "newGroup" to ctx["newGroup"]))
                            CmdUtils.playSound(sender.cast<Player>(), XSound.UI_BUTTON_CLICK)
                            OpLogger.log(sender.name, "MOVE", "${ctx["oldGroup"]} ${ctx["name"]} -> ${ctx["newGroup"]}")
                        } catch (e: IllegalArgumentException) {
                            sender.sendMessage("§c${e.message}")
                        }
                    }
                }
            }
        }
    }

    val fav = subCommand {
        dynamic("group") {
            suggestUncheck { DataManager.getGroups().toList() }
            dynamic("name") {
                suggestUncheck { DataManager.getItemKeys(ctx["group"]) }
                exec<ProxyPlayer> {
                    val player = sender.cast<Player>()
                    val group = ctx["group"]
                    val name = ctx["name"]
                    if (DataManager.isFavorite(player.uniqueId, group, name)) {
                        DataManager.removeFavorite(player.uniqueId, group, name)
                        sender.sendMessage(RuItemSave.msg("fav-remove", "group" to group, "name" to name))
                    } else {
                        DataManager.addFavorite(player.uniqueId, group, name)
                        sender.sendMessage(RuItemSave.msg("fav-add", "group" to group, "name" to name))
                    }
                    CmdUtils.playSound(player, XSound.UI_BUTTON_CLICK)
                }
            }
        }
        exec<ProxyPlayer> {
            val player = sender.cast<Player>()
            val items = DataManager.getFavorites(player.uniqueId)
            CmdUtils.showItemList(sender, items)
        }
    }

    val give = subCommand {
        literal("group") {
            dynamic("group") {
                suggestUncheck { DataManager.getGroups().toList() }
                player("玩家") {
                    exec<ProxyCommandSender> {
                        val player = ctx["玩家"].let {
                            getProxyPlayer(it)
                        }?.cast<Player>() ?: run {
                            sender.sendMessage("目标玩家不存在")
                            return@exec
                        }
                        val items = DataManager.getItems(ctx["group"])
                        items.forEach { (_, pair) ->
                            player.giveItem(pair.first.clone())
                        }
                        sender.sendMessage(RuItemSave.msg("batch-give-success", "group" to ctx["group"], "count" to items.size, "player" to player.name))
                        OpLogger.log(sender.name, "GIVE_GROUP", "${ctx["group"]} -> ${player.name} (${items.size} items)")
                    }
                }
            }
        }
        dynamic("group") {
            suggestUncheck { DataManager.getGroups().toList() }
            dynamic("name") {
                suggestUncheck { DataManager.getItemKeys(ctx["group"]) }
                player("玩家") {
                    exec<ProxyCommandSender> {
                        val player = ctx["玩家"].let {
                            getProxyPlayer(it)
                        }?.cast<Player>() ?: run {
                            sender.sendMessage("目标玩家不存在")
                            return@exec
                        }
                        try {
                            val item = DataManager.getItem(ctx["group"], ctx["name"])
                            if (item != null) {
                                player.giveItem(item)
                                sender.sendMessage("§a已将物品给予 ${player.name}")
                                player.sendMessage("§a你收到了一个物品")
                                OpLogger.log(sender.name, "GIVE", "${ctx["group"]} ${ctx["name"]} -> ${player.name}")
                            } else {
                                sender.sendMessage(RuItemSave.msg("get-not-found"))
                            }
                        } catch (e: IllegalArgumentException) {
                            sender.sendMessage("§c${e.message}")
                        }
                    }

                    int("数量") {
                        exec<ProxyCommandSender> {
                            val player = ctx["玩家"].let {
                                getProxyPlayer(it)
                            }?.cast<Player>() ?: run {
                                sender.sendMessage("目标玩家不存在")
                                return@exec
                            }
                            try {
                                val item = DataManager.getItem(ctx["group"], ctx["name"])
                                if (item != null) {
                                    player.giveItem(item, args.toInt())
                                    sender.sendMessage("§a已将物品给予 ${player.name}")
                                    player.sendMessage("§a你收到了 $args 个物品")
                                    OpLogger.log(sender.name, "GIVE", "${ctx["group"]} ${ctx["name"]} x$args -> ${player.name}")
                                } else {
                                    sender.sendMessage(RuItemSave.msg("get-not-found"))
                                }
                            } catch (e: IllegalArgumentException) {
                                sender.sendMessage("§c${e.message}")
                            }
                        }
                        bool("是否静默发送") {
                            exec<ProxyCommandSender> {
                                val player = ctx["玩家"].let {
                                    getProxyPlayer(it)
                                }?.cast<Player>() ?: run {
                                    sender.sendMessage("目标玩家不存在")
                                    return@exec
                                }
                                try {
                                    val item = DataManager.getItem(ctx["group"], ctx["name"])
                                    if (item != null) {
                                        player.giveItem(item, ctx["数量"].toInt())
                                        sender.sendMessage("§a已将物品给予 ${player.name}")
                                        OpLogger.log(sender.name, "GIVE", "${ctx["group"]} ${ctx["name"]} x${ctx["数量"]} -> ${player.name} (silent)")
                                    } else {
                                        sender.sendMessage(RuItemSave.msg("get-not-found"))
                                    }
                                } catch (e: IllegalArgumentException) {
                                    sender.sendMessage("§c${e.message}")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
