package com.dakuo.ruitemsave.cmd

import com.dakuo.ruitemsave.DataManager
import com.dakuo.rulib.common.cmd.reload.reload
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import taboolib.common.platform.ProxyCommandSender
import taboolib.common.platform.ProxyPlayer
import taboolib.common.platform.command.*
import taboolib.common.platform.function.getProxyPlayer
import taboolib.expansion.createHelper
import taboolib.library.xseries.XSound
import taboolib.module.chat.ComponentText
import taboolib.module.chat.Components
import taboolib.module.chat.StandardColors
import taboolib.module.chat.colored
import taboolib.module.chat.impl.DefaultComponent
import taboolib.module.nms.*
import taboolib.platform.util.giveItem
import taboolib.platform.util.hoverItem
import taboolib.platform.util.isAir
import taboolib.platform.util.nextChatInTick

@CommandHeader("ruitemsave", ["itemsave", "is"], permission = "ruitemsave.use")
object CmdHandler {

    private const val NO_ITEM_MESSAGE = "§f§l[§6§l!§f§l] §6§l手中没有物品!"

    @CommandBody
    val main = mainCommand {
        createHelper()
    }

    @CommandBody(permission = "ruitemsave.admin")
    val reload = subCommand {
        reload()
    }

    @CommandBody
    val toString = subCommand {
        exec<ProxyPlayer> {
            val item = sender.cast<Player>().inventory.itemInMainHand
            if (item.isAir()) {
                sender.sendMessage(NO_ITEM_MESSAGE)
                return@exec
            }
            val serializeTag = serializeTagToComponent(item.getItemTag())
            sender.sendMessage("§7§m------------------------------§f§l[§a§lNBT信息§f§l]§7§m-------------------------------")
            serializeTag.sendTo(sender)
            sender.sendMessage("§7§m----------------------------------------------------------------------")
        }
    }

    @CommandBody
    val save = subCommand {
        dynamic("group") {
            suggestUncheck {
                DataManager.getGroups().toList()
            }
            dynamic("name") {
                suggestUncheck {
                    DataManager.getItemKeys(ctx["group"])
                }
                exec<ProxyPlayer> {
                    val item = sender.cast<Player>().inventory.itemInMainHand
                    if (item.isAir()) {                        sender.sendMessage(NO_ITEM_MESSAGE)
                        return@exec
                    }
                    DataManager.saveItem(ctx["group"], ctx["name"], item)
                    sender.sendMessage("§a物品已保存")
                }
            }
        }
    }

    @CommandBody
    val get = subCommand {
        dynamic("group") {
            suggestUncheck {
                DataManager.getGroups().toList()
            }
            dynamic("name") {
                suggestUncheck {
                    DataManager.getItemKeys(ctx["group"])
                }
                exec<ProxyPlayer> {
                    try {
                        val item = DataManager.getItem(ctx["group"], ctx["name"])
                        if (item != null) {
                            sender.cast<Player>().giveItem(item)
                            sender.sendMessage("§a获取物品成功")
                        } else {
                            sender.sendMessage("§c未找到该物品")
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
                                sender.sendMessage("§a获取物品成功")
                            } else {
                                sender.sendMessage("§c未找到该物品")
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
                                } else {
                                    sender.sendMessage("§c未找到该物品")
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

    @CommandBody
    val del = subCommand {
        dynamic("group") {
            suggestUncheck {
                DataManager.getGroups().toList()
            }
            dynamic("name") {
                suggestUncheck {
                    DataManager.getItemKeys(ctx["group"])
                }
                exec<ProxyPlayer> {
                    DataManager.delItem(ctx["group"], ctx["name"])
                    sender.sendMessage("§a物品已删除")
                }
            }
        }
    }
    
    @CommandBody 
    val list = subCommand {
        // 通用的物品列表显示逻辑
        fun showItemList(sender: ProxyPlayer, items: Map<String, Pair<ItemStack, Long>>, page: Int = 1) {
            if (items.isEmpty()) {
                sender.sendMessage("§c没有找到任何物品")
                XSound.BLOCK_NOTE_BLOCK_HAT.play(sender.cast<Player>())
                return
            }

            // 先对所有物品进行排序,再分页
            val sortedItems = items.entries.sortedByDescending { it.value.second }
            val pageSize = 10
            val totalPages = (sortedItems.size + pageSize - 1) / pageSize
            
            if (page < 1 || page > totalPages) {
                sender.sendMessage("§c无效的页码,总页数: $totalPages")
                XSound.BLOCK_NOTE_BLOCK_HAT.play(sender.cast<Player>())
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

        literal("group"){
            dynamic("组名", optional = true) {
                suggestUncheck {
                    DataManager.getGroups().toList()
                }
                exec<ProxyPlayer> {
                    val items = DataManager.getItems(ctx["组名"])
                    showItemList(sender, items)
                }
            }
        }

        literal("search"){
            dynamic("搜索词") {
                exec<ProxyPlayer> {
                    val items = DataManager.getItems().filter { (key, _) ->
                        val groupAndName = key.split(" ")
                        groupAndName[1].contains(args)
                    }
                    showItemList(sender, items)
                }
            }
        }

        literal("page"){
            int("页数") {
                exec<ProxyPlayer> {
                    val items = DataManager.getItems()
                    showItemList(sender, items, args.toInt())
                }
            }
        }

        exec<ProxyPlayer> {
            val items = DataManager.getItems()
            showItemList(sender, items)
        }
    }

    /**
     * 编辑手上的物品
     */
    @CommandBody
    val edit = subCommand {
        exec<ProxyPlayer> {
            val item = sender.cast<Player>().inventory.itemInMainHand
            if (item.isAir()) {
                sender.sendMessage(NO_ITEM_MESSAGE)
                XSound.BLOCK_NOTE_BLOCK_HAT.play(sender.cast<Player>())
                return@exec
            }

            val meta = item.itemMeta ?: Bukkit.getItemFactory().getItemMeta(item.type)
            val componentText = Components.empty()
            
            componentText.append("§7§m------------------------------§f§l[§a§l物品编辑§f§l]§7§m-------------------------------").newLine()
                .append("§7- §f物品名称: §e${item.getName()}").newLine()
                .append("  ").append("§a[修改名称]").hoverText("§7点击修改物品名称").clickRunCommand("/is edit name").newLine()
                .append("§7- §f物品描述:").newLine()

            val lore = meta?.lore ?: mutableListOf()
            lore.forEachIndexed { index, line ->
                componentText.append("  §7${index + 1}. §f$line")
                    .append("    ")
                    .append("§a[修改]").hoverText("§7点击修改此行").clickRunCommand("/is edit lore set ${index + 1}")
                    .append(" ")
                    .append("§c[删除]").hoverText("§7点击删除此行").clickRunCommand("/is edit lore del ${index + 1}")
                    .newLine()
            }

            componentText.append("  ")
                .append("§a[添加描述]").hoverText("§7点击添加描述").clickRunCommand("/is edit lore add")
                .newLine()
                .append("§7§m-------------------------------------------------------------------------")

            componentText.sendTo(sender)
        }

        literal("name") {
            exec<ProxyPlayer> {
                val player = sender.cast<Player>()
                if (player.inventory.itemInMainHand.isAir()) {
                    sender.sendMessage(NO_ITEM_MESSAGE)
                    XSound.BLOCK_NOTE_BLOCK_HAT.play(player)
                    return@exec
                }
                sender.sendMessage("§7请输入新的物品名称,输入 cancel 取消")
                player.nextChatInTick(20 * 5, { input ->
                    if (input.equals("cancel", true)) {
                        sender.sendMessage("§c已取消修改")
                        return@nextChatInTick
                    }
                    val item = player.inventory.itemInMainHand
                    val meta = item.itemMeta ?: Bukkit.getItemFactory().getItemMeta(item.type)
                    meta!!.setDisplayName(input.colored())
                    item.itemMeta = meta
                    sender.sendMessage("§a物品名称已修改")
                }, {
                    sender.sendMessage("§c输入超时,已取消修改")
                }, {
                    sender.sendMessage("§c已取消修改")
                })
            }
            dynamic {
                exec<ProxyPlayer> {
                    val item = sender.cast<Player>().inventory.itemInMainHand
                    if (item.isAir()) {
                        sender.sendMessage(NO_ITEM_MESSAGE)
                        XSound.BLOCK_NOTE_BLOCK_HAT.play(sender.cast<Player>())
                        return@exec
                    }
                    val meta = item.itemMeta ?: Bukkit.getItemFactory().getItemMeta(item.type)
                    meta!!.setDisplayName(args.colored())
                    item.itemMeta = meta
                    sender.sendMessage("§a物品名称已修改")
                }
            }
        }

        literal("lore") {
            literal("add") {
                exec<ProxyPlayer> {
                    val player = sender.cast<Player>()
                    if (player.inventory.itemInMainHand.isAir()) {
                        sender.sendMessage(NO_ITEM_MESSAGE)
                        XSound.BLOCK_NOTE_BLOCK_HAT.play(player)
                        return@exec
                    }
                    sender.sendMessage("§7请输入要添加的描述,输入 cancel 取消")
                    player.nextChatInTick(20 * 5, { input ->
                        if (input.equals("cancel", true)) {
                            sender.sendMessage("§c已取消添加")
                            return@nextChatInTick
                        }
                        val item = player.inventory.itemInMainHand
                        val meta = item.itemMeta ?: Bukkit.getItemFactory().getItemMeta(item.type)
                        val lore = meta!!.lore ?: mutableListOf()
                        lore.add(input.colored())
                        meta.lore = lore
                        item.itemMeta = meta
                        sender.sendMessage("§a物品描述已添加")
                    }, {
                        sender.sendMessage("§c输入超时,已取消添加")
                    }, {
                        sender.sendMessage("§c已取消添加")
                    })
                }
                dynamic {
                    exec<ProxyPlayer> {
                        val item = sender.cast<Player>().inventory.itemInMainHand
                        if (item.isAir()) {
                            sender.sendMessage(NO_ITEM_MESSAGE)
                            XSound.BLOCK_NOTE_BLOCK_HAT.play(sender.cast<Player>())
                            return@exec
                        }
                        val meta = item.itemMeta ?: Bukkit.getItemFactory().getItemMeta(item.type)
                        val lore = meta!!.lore ?: mutableListOf()
                        lore.add(args.colored())
                        meta.lore = lore
                        item.itemMeta = meta
                        sender.sendMessage("§a物品描述已添加")
                    }
                }
            }

            literal("set") {
                dynamic("行") {
                    suggest {
                        val item = sender.cast<Player>().inventory.itemInMainHand
                        if (item.isAir()) {
                            sender.sendMessage(NO_ITEM_MESSAGE)
                            return@suggest emptyList()
                        }
                        val meta = item.itemMeta
                        val lore = meta?.lore ?: return@suggest emptyList()
                        return@suggest (1..lore.size).map { it.toString() }
                    }
                    exec<ProxyPlayer> {
                        val player = sender.cast<Player>()
                        if (player.inventory.itemInMainHand.isAir()) {
                            sender.sendMessage(NO_ITEM_MESSAGE)
                            XSound.BLOCK_NOTE_BLOCK_HAT.play(player)
                            return@exec
                        }
                        val line = (ctx["行"].toIntOrNull() ?: return@exec) - 1
                        val item = player.inventory.itemInMainHand
                        val meta = item.itemMeta
                        val lore = meta?.lore ?: return@exec
                        if (line < 0 || line >= lore.size) {
                            sender.sendMessage("§c行数超出范围")
                            XSound.BLOCK_NOTE_BLOCK_HAT.play(player)
                            return@exec
                        }
                        sender.sendMessage("§7请输入新的描述,输入 cancel 取消")
                        player.nextChatInTick(20 * 5, { input ->
                            if (input.equals("cancel", true)) {
                                sender.sendMessage("§c已取消修改")
                                return@nextChatInTick
                            }
                            lore[line] = input.colored()
                            meta.lore = lore
                            item.itemMeta = meta
                            sender.sendMessage("§a物品描述已修改")
                        }, {
                            sender.sendMessage("§c输入超时,已取消修改")
                        }, {
                            sender.sendMessage("§c已取消修改")
                        })
                    }
                    dynamic {
                        exec<ProxyPlayer> {
                            val item = sender.cast<Player>().inventory.itemInMainHand
                            if (item.isAir()) {
                                sender.sendMessage(NO_ITEM_MESSAGE)
                                XSound.BLOCK_NOTE_BLOCK_HAT.play(sender.cast<Player>())
                                return@exec
                            }
                            val meta = item.itemMeta ?: Bukkit.getItemFactory().getItemMeta(item.type)
                            val lore = meta!!.lore ?: mutableListOf()
                            val line = (ctx["行"].toIntOrNull() ?: return@exec) - 1
                            if (line < 0 || line >= lore.size) {
                                sender.sendMessage("§c行数超出范围")
                                XSound.BLOCK_NOTE_BLOCK_HAT.play(sender.cast<Player>())
                                return@exec
                            }
                            lore[line] = args.colored()
                            meta.lore = lore
                            item.itemMeta = meta
                            sender.sendMessage("§a物品描述已修改")
                        }
                    }
                }
            }

            literal("del", "remove") {
                dynamic("行") {
                    suggest {
                        val item = sender.cast<Player>().inventory.itemInMainHand
                        if (item.isAir()) {
                            sender.sendMessage(NO_ITEM_MESSAGE)
                            return@suggest emptyList()
                        }
                        val meta = item.itemMeta
                        val lore = meta?.lore ?: return@suggest emptyList()
                        return@suggest (1..lore.size).map { it.toString() }
                    }
                    exec<ProxyPlayer> {
                        val item = sender.cast<Player>().inventory.itemInMainHand
                        if (item.isAir()) {
                            sender.sendMessage(NO_ITEM_MESSAGE)
                            XSound.BLOCK_NOTE_BLOCK_HAT.play(sender.cast<Player>())
                            return@exec
                        }
                        val meta = item.itemMeta
                        val lore = meta?.lore ?: return@exec
                        val line = (ctx["行"].toIntOrNull() ?: return@exec) - 1
                        if (line < 0 || line >= lore.size) {
                            sender.sendMessage("§c行数超出范围")
                            XSound.BLOCK_NOTE_BLOCK_HAT.play(sender.cast<Player>())
                            return@exec
                        }
                        lore.removeAt(line)
                        meta.lore = lore
                        item.itemMeta = meta
                        sender.sendMessage("§a物品描述已删除")
                    }
                }
            }
        }
    }

    @CommandBody(permission = "ruitemsave.admin")
    val give = subCommand {
        dynamic("group") {
            suggestUncheck {
                DataManager.getGroups().toList()
            }
            dynamic("name") {
                suggestUncheck {
                    DataManager.getItemKeys(ctx["group"])
                }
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
                            } else {
                                sender.sendMessage("§c未找到该物品")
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
                                } else {
                                    sender.sendMessage("§c未找到该物品")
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
                                    } else {
                                        sender.sendMessage("§c未找到该物品")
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

    private fun serializeTagToComponent(tag: ItemTag, indentLevel: Int = 0): ComponentText {
        val indent = "  ".repeat(indentLevel)
        return DefaultComponent().apply {
            tag.forEach { (key, value) ->
                val typeLabel = "(${value.type.name.lowercase()})"
                append("$indent§7$key ")
                    .hoverText(key)
                    .clickSuggestCommand(key)
                    .append("§6$typeLabel§f: ")

                when (value.type) {
                    ItemTagType.COMPOUND -> {
                        newLine().append(serializeTagToComponent(value.asCompound(), indentLevel + 1))
                    }

                    ItemTagType.LIST -> {
                        newLine().append(serializeListToComponent(value.asList(), indentLevel + 1))
                    }

                    else -> {
                        serializeData(value).asString.let { valueString ->
                            append("§f$valueString")
                                .hoverText(valueString)
                                .clickSuggestCommand(valueString)
                                .newLine()
                        }
                    }
                }
            }
        }
    }

    private fun serializeListToComponent(tagList: ItemTagList, indentLevel: Int): ComponentText {
        val indent = "  ".repeat(indentLevel)
        return DefaultComponent().apply {
            tagList.forEach { value ->
                append("$indent§7- ")
                when (value.type) {
                    ItemTagType.COMPOUND -> {
                        value.asCompound().let { compound ->
                            compound.keys.toList().takeIf { it.isNotEmpty() }?.let { keys ->
                                val firstKey = keys[0]
                                compound[firstKey]?.let { firstValue ->
                                    appendCompoundEntry(firstKey, firstValue, indentLevel)
                                    keys.drop(1).forEach { key ->
                                        compound[key]?.let { v ->
                                            append("  ".repeat(indentLevel + 1))
                                            appendCompoundEntry(key, v, indentLevel)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        serializeData(value).asString.let { valueString ->
                            append(valueString)
                                .hoverText(valueString)
                                .clickSuggestCommand(valueString)
                                .newLine()
                        }
                    }
                }
            }
        }
    }

    private fun DefaultComponent.appendCompoundEntry(key: String, value: ItemTagData, indentLevel: Int) {
        val valueString = serializeData(value).asString
        append(Components.text(key).color(StandardColors.GRAY).hoverText(key).clickSuggestCommand(key))
            .append(" (${value.type.name.lowercase()}): ").color(StandardColors.GOLD)
            .append(
                Components.text(valueString).color(StandardColors.WHITE).hoverText(valueString)
                    .clickSuggestCommand(valueString)
            )
            .newLine()
    }

    private fun serializeTag(tag: ItemTag) = JsonObject().apply {
        tag.forEach { (k, v) ->
            add("$k (${v.type.name.lowercase()})", serializeData(v))
        }
    }

    private fun serializeList(tagList: ItemTagList) = JsonArray().apply {
        tagList.forEach { add(serializeData(it)) }
    }

    private fun serializeData(tagData: ItemTagData): JsonElement = when (tagData.type) {
        ItemTagType.COMPOUND -> serializeTag(tagData.asCompound())
        ItemTagType.LIST -> serializeList(tagData.asList())
        ItemTagType.BYTE -> JsonPrimitive(tagData.asByte().toString())
        ItemTagType.SHORT -> JsonPrimitive(tagData.asShort().toString())
        ItemTagType.INT -> JsonPrimitive(tagData.asInt().toString())
        ItemTagType.LONG -> JsonPrimitive(tagData.asLong().toString())
        ItemTagType.FLOAT -> JsonPrimitive(tagData.asFloat().toString())
        ItemTagType.DOUBLE -> JsonPrimitive(tagData.asDouble().toString())
        ItemTagType.STRING, ItemTagType.END -> JsonPrimitive(tagData.asString())
        ItemTagType.INT_ARRAY -> JsonPrimitive("[" + tagData.asIntArray().joinToString(",") { it.toString() } + "]")
        ItemTagType.BYTE_ARRAY -> JsonPrimitive("[" + tagData.asByteArray().joinToString(",") { it.toString() } + "]")
        ItemTagType.LONG_ARRAY -> JsonPrimitive("[" + tagData.asLongArray().joinToString(",") { it.toString() } + "]")
    }
}
