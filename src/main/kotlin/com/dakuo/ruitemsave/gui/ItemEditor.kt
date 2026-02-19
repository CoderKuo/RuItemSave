package com.dakuo.ruitemsave.gui

import com.dakuo.ruitemsave.RuItemSave
import org.bukkit.Bukkit
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemFlag
import taboolib.common.platform.function.submit
import taboolib.library.xseries.XMaterial
import taboolib.library.xseries.XSound
import taboolib.module.chat.colored
import taboolib.module.nms.*
import taboolib.module.ui.openMenu
import taboolib.module.ui.type.Chest
import taboolib.module.ui.type.PageableChest
import taboolib.platform.util.buildItem
import taboolib.platform.util.isAir
import taboolib.platform.util.nextChatInTick

object ItemEditor {

    private const val CHAT_TIMEOUT = 20L * 30 // 30秒

    // ==================== 主菜单 ====================

    fun open(player: Player) {
        val item = player.inventory.itemInMainHand
        if (item.isAir()) {
            player.sendMessage(RuItemSave.msg("no-item"))
            playSound(player, XSound.BLOCK_NOTE_BLOCK_HAT)
            return
        }
        player.openMenu<Chest>("物品编辑") {
            rows(5)
            map(
                "####I####",
                "#ABCD####",
                "#EFGH####",
                "####N####",
                "#########"
            )
            set('#', buildItem(XMaterial.GRAY_STAINED_GLASS_PANE) { name = " " })

            // I = 物品实时预览
            set('I', item.clone())

            // A = 名称编辑
            set('A', buildItem(XMaterial.NAME_TAG) {
                name = "§e修改名称"
                val currentName = item.itemMeta?.displayName ?: "§7(无)"
                lore += "§7当前: $currentName"
                lore += ""
                lore += "§a点击修改"
            }) {
                clicker.closeInventory()
                clicker.sendMessage("§7请输入新的物品名称，输入 cancel 取消")
                clicker.nextChatInTick(CHAT_TIMEOUT, { input ->
                    if (input.equals("cancel", true)) {
                        clicker.sendMessage("§c已取消")
                        submit { open(clicker) }
                        return@nextChatInTick
                    }
                    val it = clicker.inventory.itemInMainHand
                    if (it.isAir()) return@nextChatInTick
                    val meta = it.itemMeta ?: Bukkit.getItemFactory().getItemMeta(it.type)
                    meta!!.setDisplayName(input.colored())
                    it.itemMeta = meta
                    clicker.sendMessage("§a物品名称已修改")
                    submit { open(clicker) }
                }, {
                    clicker.sendMessage("§c输入超时")
                    submit { open(clicker) }
                }, {
                    clicker.sendMessage("§c已取消")
                    submit { open(clicker) }
                })
            }

            // B = 描述编辑
            set('B', buildItem(XMaterial.WRITABLE_BOOK) {
                name = "§e修改描述"
                val currentLore = item.itemMeta?.lore
                if (currentLore.isNullOrEmpty()) {
                    lore += "§7当前: §7(无)"
                } else {
                    lore += "§7当前 ${currentLore.size} 行"
                }
                lore += ""
                lore += "§a点击编辑"
            }) {
                submit { openLoreEditor(clicker) }
            }

            // C = 附魔编辑
            set('C', buildItem(XMaterial.ENCHANTED_BOOK) {
                name = "§e附魔编辑"
                val enchants = item.enchantments
                if (enchants.isEmpty()) {
                    lore += "§7当前: §7(无)"
                } else {
                    lore += "§7当前 ${enchants.size} 个附魔"
                }
                lore += ""
                lore += "§a点击编辑"
            }) {
                submit { openEnchantEditor(clicker) }
            }

            // D = 隐藏标志
            set('D', buildItem(XMaterial.CYAN_BANNER) {
                name = "§e隐藏标志"
                val flags = item.itemMeta?.itemFlags ?: emptySet()
                lore += "§7已启用 ${flags.size} 个标志"
                lore += ""
                lore += "§a点击编辑"
            }) {
                submit { openFlagEditor(clicker) }
            }

            // E = 无法破坏 (直接切换)
            val isUnbreakable = try { item.itemMeta?.isUnbreakable == true } catch (_: Throwable) { false }
            set('E', buildItem(if (isUnbreakable) XMaterial.GREEN_WOOL else XMaterial.RED_WOOL) {
                name = "§e无法破坏"
                lore += if (isUnbreakable) "§a已启用" else "§c已关闭"
                lore += ""
                lore += "§a点击切换"
            }) {
                val it = clicker.inventory.itemInMainHand
                if (it.isAir()) return@set
                val meta = it.itemMeta ?: return@set
                try {
                    meta.isUnbreakable = !meta.isUnbreakable
                    it.itemMeta = meta
                    playSound(clicker, XSound.UI_BUTTON_CLICK)
                } catch (_: Throwable) {}
                submit { open(clicker) }
            }

            // F = 自定义模型数据
            val currentCmd = try { item.itemMeta?.customModelData ?: -1 } catch (_: Throwable) { -1 }
            set('F', buildItem(XMaterial.PAINTING) {
                name = "§e自定义模型数据"
                lore += if (currentCmd > 0) "§7当前: §f$currentCmd" else "§7当前: §7(无)"
                lore += ""
                lore += "§a点击修改"
            }) {
                clicker.closeInventory()
                clicker.sendMessage("§7请输入模型数据(数字)，输入 0 或 clear 清除，输入 cancel 取消")
                clicker.nextChatInTick(CHAT_TIMEOUT, { input ->
                    if (input.equals("cancel", true)) {
                        clicker.sendMessage("§c已取消")
                        submit { open(clicker) }
                        return@nextChatInTick
                    }
                    val it = clicker.inventory.itemInMainHand
                    if (it.isAir()) return@nextChatInTick
                    val meta = it.itemMeta ?: return@nextChatInTick
                    try {
                        if (input.equals("clear", true) || input == "0") {
                            meta.setCustomModelData(null)
                            clicker.sendMessage("§a已清除模型数据")
                        } else {
                            val value = input.toIntOrNull()
                            if (value == null) {
                                clicker.sendMessage("§c请输入有效数字")
                                submit { open(clicker) }
                                return@nextChatInTick
                            }
                            meta.setCustomModelData(value)
                            clicker.sendMessage("§a模型数据已设为 $value")
                        }
                        it.itemMeta = meta
                    } catch (_: Throwable) {
                        clicker.sendMessage("§c当前版本不支持此功能")
                    }
                    submit { open(clicker) }
                }, {
                    clicker.sendMessage("§c输入超时")
                    submit { open(clicker) }
                }, {
                    clicker.sendMessage("§c已取消")
                    submit { open(clicker) }
                })
            }

            // G = 可破坏方块
            set('G', buildItem(XMaterial.IRON_PICKAXE) {
                name = "§e可破坏方块"
                lore += "§7(CanDestroy)"
                lore += ""
                lore += "§a点击编辑"
            }) {
                submit { openBlockListEditor(clicker, "CanDestroy", "可破坏方块") }
            }

            // H = 可放置方块
            set('H', buildItem(XMaterial.GRASS_BLOCK) {
                name = "§e可放置方块"
                lore += "§7(CanPlaceOn)"
                lore += ""
                lore += "§a点击编辑"
            }) {
                submit { openBlockListEditor(clicker, "CanPlaceOn", "可放置方块") }
            }

            // N = NBT编辑器
            set('N', buildItem(XMaterial.COMMAND_BLOCK) {
                name = "§eNBT编辑器"
                lore += "§7编辑物品NBT数据"
                lore += ""
                lore += "§a点击打开"
            }) {
                submit { openNbtEditor(clicker, emptyList()) }
            }

            onClick(lock = true) {}
        }
    }

    // ==================== 描述编辑子菜单 ====================

    private fun openLoreEditor(player: Player) {
        val item = player.inventory.itemInMainHand
        if (item.isAir()) { open(player); return }
        val loreList = item.itemMeta?.lore ?: mutableListOf()

        player.openMenu<PageableChest<IndexedValue<String>>>("描述编辑") {
            rows(6)
            map(
                "#########",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "##A<#>B##",
                "#########"
            )
            set('#', buildItem(XMaterial.GRAY_STAINED_GLASS_PANE) { name = " " })

            // A = 添加新行
            set('A', buildItem(XMaterial.LIME_DYE) {
                name = "§a添加新行"
            }) {
                clicker.closeInventory()
                clicker.sendMessage("§7请输入新的描述行，输入 cancel 取消")
                clicker.nextChatInTick(CHAT_TIMEOUT, { input ->
                    if (input.equals("cancel", true)) {
                        clicker.sendMessage("§c已取消")
                        submit { openLoreEditor(clicker) }
                        return@nextChatInTick
                    }
                    val it = clicker.inventory.itemInMainHand
                    if (it.isAir()) return@nextChatInTick
                    val meta = it.itemMeta ?: return@nextChatInTick
                    val lore = meta.lore ?: mutableListOf()
                    lore.add(input.colored())
                    meta.lore = lore
                    it.itemMeta = meta
                    clicker.sendMessage("§a描述已添加")
                    submit { openLoreEditor(clicker) }
                }, {
                    clicker.sendMessage("§c输入超时")
                    submit { openLoreEditor(clicker) }
                }, {
                    clicker.sendMessage("§c已取消")
                    submit { openLoreEditor(clicker) }
                })
            }

            // B = 返回主菜单
            set('B', buildItem(XMaterial.ARROW) {
                name = "§f返回"
            }) {
                submit { open(clicker) }
            }

            slotsBy('@')
            elements { loreList.withIndex().toList() }

            onGenerate { _, element, _, _ ->
                buildItem(XMaterial.PAPER) {
                    name = "§f${element.value}"
                    lore += "§7第 ${element.index + 1} 行"
                    lore += ""
                    lore += "§a左键 §7修改此行"
                    lore += "§c右键 §7删除此行"
                }
            }

            onClick { event, element ->
                val click = event.clickEvent()
                val p = event.clicker
                when {
                    click.isLeftClick -> {
                        p.closeInventory()
                        p.sendMessage("§7请输入新的内容，输入 cancel 取消")
                        p.nextChatInTick(CHAT_TIMEOUT, { input ->
                            if (input.equals("cancel", true)) {
                                p.sendMessage("§c已取消")
                                submit { openLoreEditor(p) }
                                return@nextChatInTick
                            }
                            val it = p.inventory.itemInMainHand
                            if (it.isAir()) return@nextChatInTick
                            val meta = it.itemMeta ?: return@nextChatInTick
                            val lore = meta.lore ?: return@nextChatInTick
                            if (element.index < lore.size) {
                                lore[element.index] = input.colored()
                                meta.lore = lore
                                it.itemMeta = meta
                                p.sendMessage("§a描述已修改")
                            }
                            submit { openLoreEditor(p) }
                        }, {
                            p.sendMessage("§c输入超时")
                            submit { openLoreEditor(p) }
                        }, {
                            p.sendMessage("§c已取消")
                            submit { openLoreEditor(p) }
                        })
                    }
                    click.isRightClick -> {
                        val it = p.inventory.itemInMainHand
                        if (it.isAir()) return@onClick
                        val meta = it.itemMeta ?: return@onClick
                        val lore = meta.lore ?: return@onClick
                        if (element.index < lore.size) {
                            lore.removeAt(element.index)
                            meta.lore = lore
                            it.itemMeta = meta
                            playSound(p, XSound.UI_BUTTON_CLICK)
                        }
                        submit { openLoreEditor(p) }
                    }
                }
            }

            setNextPage(getFirstSlot('>')) { _, hasNext ->
                buildItem(if (hasNext) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasNext) "§a下一页" else " "
                }
            }
            setPreviousPage(getFirstSlot('<')) { _, hasPrev ->
                buildItem(if (hasPrev) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasPrev) "§a上一页" else " "
                }
            }
        }
    }

    // ==================== 附魔编辑子菜单 ====================

    private fun openEnchantEditor(player: Player) {
        val item = player.inventory.itemInMainHand
        if (item.isAir()) { open(player); return }
        val enchants = item.enchantments.entries.toList()

        player.openMenu<PageableChest<Map.Entry<Enchantment, Int>>>("附魔编辑") {
            rows(6)
            map(
                "#########",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "##A<#>B##",
                "#########"
            )
            set('#', buildItem(XMaterial.GRAY_STAINED_GLASS_PANE) { name = " " })

            // A = 添加附魔
            set('A', buildItem(XMaterial.LIME_DYE) {
                name = "§a添加附魔"
            }) {
                submit { openEnchantSelector(clicker) }
            }

            // B = 返回
            set('B', buildItem(XMaterial.ARROW) {
                name = "§f返回"
            }) {
                submit { open(clicker) }
            }

            slotsBy('@')
            elements { enchants }

            onGenerate { _, element, _, _ ->
                buildItem(XMaterial.ENCHANTED_BOOK) {
                    name = "§b${getEnchantName(element.key)}"
                    lore += "§7等级: §f${element.value}"
                    lore += ""
                    lore += "§a左键 §7修改等级"
                    lore += "§c右键 §7移除附魔"
                }
            }

            onClick { event, element ->
                val click = event.clickEvent()
                val p = event.clicker
                when {
                    click.isLeftClick -> {
                        p.closeInventory()
                        p.sendMessage("§7请输入新的等级(数字)，输入 cancel 取消")
                        p.nextChatInTick(CHAT_TIMEOUT, { input ->
                            if (input.equals("cancel", true)) {
                                p.sendMessage("§c已取消")
                                submit { openEnchantEditor(p) }
                                return@nextChatInTick
                            }
                            val level = input.toIntOrNull()
                            if (level == null || level < 1) {
                                p.sendMessage("§c请输入有效的等级")
                                submit { openEnchantEditor(p) }
                                return@nextChatInTick
                            }
                            val it = p.inventory.itemInMainHand
                            if (it.isAir()) return@nextChatInTick
                            it.addUnsafeEnchantment(element.key, level)
                            p.sendMessage("§a附魔等级已修改为 $level")
                            submit { openEnchantEditor(p) }
                        }, {
                            p.sendMessage("§c输入超时")
                            submit { openEnchantEditor(p) }
                        }, {
                            p.sendMessage("§c已取消")
                            submit { openEnchantEditor(p) }
                        })
                    }
                    click.isRightClick -> {
                        val it = p.inventory.itemInMainHand
                        if (it.isAir()) return@onClick
                        it.removeEnchantment(element.key)
                        playSound(p, XSound.UI_BUTTON_CLICK)
                        submit { openEnchantEditor(p) }
                    }
                }
            }

            setNextPage(getFirstSlot('>')) { _, hasNext ->
                buildItem(if (hasNext) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasNext) "§a下一页" else " "
                }
            }
            setPreviousPage(getFirstSlot('<')) { _, hasPrev ->
                buildItem(if (hasPrev) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasPrev) "§a上一页" else " "
                }
            }
        }
    }

    // ==================== 附魔选择子菜单 ====================

    private fun openEnchantSelector(player: Player) {
        val allEnchants = Enchantment.values().toList()

        player.openMenu<PageableChest<Enchantment>>("选择附魔") {
            rows(6)
            map(
                "#########",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "##B<#>###",
                "#########"
            )
            set('#', buildItem(XMaterial.GRAY_STAINED_GLASS_PANE) { name = " " })

            // B = 返回
            set('B', buildItem(XMaterial.ARROW) {
                name = "§f返回"
            }) {
                submit { openEnchantEditor(clicker) }
            }

            slotsBy('@')
            elements { allEnchants }

            onGenerate { _, element, _, _ ->
                buildItem(XMaterial.BOOK) {
                    name = "§b${getEnchantName(element)}"
                    lore += "§7${element.key}"
                    lore += ""
                    lore += "§a点击选择"
                }
            }

            onClick { event, element ->
                val p = event.clicker
                p.closeInventory()
                p.sendMessage("§7请输入附魔等级(数字)，输入 cancel 取消")
                p.nextChatInTick(CHAT_TIMEOUT, { input ->
                    if (input.equals("cancel", true)) {
                        p.sendMessage("§c已取消")
                        submit { openEnchantEditor(p) }
                        return@nextChatInTick
                    }
                    val level = input.toIntOrNull()
                    if (level == null || level < 1) {
                        p.sendMessage("§c请输入有效的等级")
                        submit { openEnchantEditor(p) }
                        return@nextChatInTick
                    }
                    val it = p.inventory.itemInMainHand
                    if (it.isAir()) return@nextChatInTick
                    it.addUnsafeEnchantment(element, level)
                    p.sendMessage("§a已添加附魔 ${getEnchantName(element)} $level")
                    submit { openEnchantEditor(p) }
                }, {
                    p.sendMessage("§c输入超时")
                    submit { openEnchantEditor(p) }
                }, {
                    p.sendMessage("§c已取消")
                    submit { openEnchantEditor(p) }
                })
            }

            setNextPage(getFirstSlot('>')) { _, hasNext ->
                buildItem(if (hasNext) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasNext) "§a下一页" else " "
                }
            }
            setPreviousPage(getFirstSlot('<')) { _, hasPrev ->
                buildItem(if (hasPrev) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasPrev) "§a上一页" else " "
                }
            }
        }
    }

    // ==================== 隐藏标志子菜单 ====================

    private val FLAG_LIST = listOf(
        ItemFlag.HIDE_ENCHANTS,
        ItemFlag.HIDE_ATTRIBUTES,
        ItemFlag.HIDE_UNBREAKABLE,
        ItemFlag.HIDE_DESTROYS,
        ItemFlag.HIDE_PLACED_ON,
        ItemFlag.HIDE_DYE,
    )

    private fun openFlagEditor(player: Player) {
        val item = player.inventory.itemInMainHand
        if (item.isAir()) { open(player); return }
        val meta = item.itemMeta ?: return

        player.openMenu<Chest>("隐藏标志") {
            rows(3)
            map(
                "#########",
                "#ABCDEFG#",
                "####R####"
            )
            set('#', buildItem(XMaterial.GRAY_STAINED_GLASS_PANE) { name = " " })

            // 动态设置每个标志按钮
            val chars = listOf('A', 'B', 'C', 'D', 'E', 'F')
            FLAG_LIST.forEachIndexed { index, flag ->
                if (index >= chars.size) return@forEachIndexed
                val enabled = meta.hasItemFlag(flag)
                set(chars[index], buildItem(if (enabled) XMaterial.LIME_STAINED_GLASS_PANE else XMaterial.RED_STAINED_GLASS_PANE) {
                    name = "§e${flag.name}"
                    lore += if (enabled) "§a已启用" else "§c已关闭"
                    lore += ""
                    lore += "§a点击切换"
                }) {
                    val it = clicker.inventory.itemInMainHand
                    if (it.isAir()) return@set
                    val m = it.itemMeta ?: return@set
                    if (m.hasItemFlag(flag)) {
                        m.removeItemFlags(flag)
                    } else {
                        m.addItemFlags(flag)
                    }
                    it.itemMeta = m
                    playSound(clicker, XSound.UI_BUTTON_CLICK)
                    submit { openFlagEditor(clicker) }
                }
            }

            // G位 - 尝试加载HIDE_ARMOR_TRIM，版本不支持则留空
            try {
                val trimFlag = ItemFlag.valueOf("HIDE_ARMOR_TRIM")
                val trimEnabled = meta.hasItemFlag(trimFlag)
                set('G', buildItem(if (trimEnabled) XMaterial.LIME_STAINED_GLASS_PANE else XMaterial.RED_STAINED_GLASS_PANE) {
                    name = "§eHIDE_ARMOR_TRIM"
                    lore += if (trimEnabled) "§a已启用" else "§c已关闭"
                    lore += ""
                    lore += "§a点击切换"
                }) {
                    val it = clicker.inventory.itemInMainHand
                    if (it.isAir()) return@set
                    val m = it.itemMeta ?: return@set
                    if (m.hasItemFlag(trimFlag)) {
                        m.removeItemFlags(trimFlag)
                    } else {
                        m.addItemFlags(trimFlag)
                    }
                    it.itemMeta = m
                    playSound(clicker, XSound.UI_BUTTON_CLICK)
                    submit { openFlagEditor(clicker) }
                }
            } catch (_: Throwable) {
                set('G', buildItem(XMaterial.GRAY_STAINED_GLASS_PANE) { name = " " })
            }

            // R = 返回
            set('R', buildItem(XMaterial.ARROW) {
                name = "§f返回"
            }) {
                submit { open(clicker) }
            }

            onClick(lock = true) {}
        }
    }

    // ==================== 可破坏/可放置方块编辑 ====================

    private fun openBlockListEditor(player: Player, nbtKey: String, title: String) {
        val item = player.inventory.itemInMainHand
        if (item.isAir()) { open(player); return }

        val tag = item.getItemTag()
        val blockList = mutableListOf<String>()
        tag[nbtKey]?.let { data ->
            if (data.type == ItemTagType.LIST) {
                data.asList().forEach { entry ->
                    blockList.add(entry.asString())
                }
            }
        }

        player.openMenu<PageableChest<String>>(title) {
            rows(5)
            map(
                "#########",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "##A<#>B##",
                "#########"
            )
            set('#', buildItem(XMaterial.GRAY_STAINED_GLASS_PANE) { name = " " })

            // A = 添加方块
            set('A', buildItem(XMaterial.LIME_DYE) {
                name = "§a添加方块"
                lore += "§7输入方块ID，如 minecraft:stone"
            }) {
                clicker.closeInventory()
                clicker.sendMessage("§7请输入方块ID(如 minecraft:stone)，输入 cancel 取消")
                clicker.nextChatInTick(CHAT_TIMEOUT, { input ->
                    if (input.equals("cancel", true)) {
                        clicker.sendMessage("§c已取消")
                        submit { openBlockListEditor(clicker, nbtKey, title) }
                        return@nextChatInTick
                    }
                    val blockId = if (input.contains(":")) input else "minecraft:$input"
                    val it = clicker.inventory.itemInMainHand
                    if (it.isAir()) return@nextChatInTick
                    val t = it.getItemTag()
                    val list = if (t.containsKey(nbtKey)) {
                        t[nbtKey]!!.asList()
                    } else {
                        ItemTagList()
                    }
                    list.add(ItemTagData(blockId))
                    t[nbtKey] = list
                    t.saveTo(it)
                    clicker.sendMessage("§a已添加 $blockId")
                    submit { openBlockListEditor(clicker, nbtKey, title) }
                }, {
                    clicker.sendMessage("§c输入超时")
                    submit { openBlockListEditor(clicker, nbtKey, title) }
                }, {
                    clicker.sendMessage("§c已取消")
                    submit { openBlockListEditor(clicker, nbtKey, title) }
                })
            }

            // B = 返回
            set('B', buildItem(XMaterial.ARROW) {
                name = "§f返回"
            }) {
                submit { open(clicker) }
            }

            slotsBy('@')
            elements { blockList }

            onGenerate { _, element, _, _ ->
                val material = try {
                    val matName = element.removePrefix("minecraft:").uppercase()
                    XMaterial.matchXMaterial(matName).orElse(XMaterial.STONE)
                } catch (_: Throwable) { XMaterial.STONE }
                buildItem(material) {
                    name = "§f$element"
                    lore += ""
                    lore += "§c右键 §7移除"
                }
            }

            onClick { event, element ->
                val click = event.clickEvent()
                val p = event.clicker
                if (click.isRightClick) {
                    val it = p.inventory.itemInMainHand
                    if (it.isAir()) return@onClick
                    val t = it.getItemTag()
                    val list = t[nbtKey]?.asList() ?: return@onClick
                    val iter = list.iterator()
                    while (iter.hasNext()) {
                        if (iter.next().asString() == element) {
                            iter.remove()
                            break
                        }
                    }
                    if (list.isEmpty()) {
                        t.remove(nbtKey)
                    } else {
                        t[nbtKey] = list
                    }
                    t.saveTo(it)
                    playSound(p, XSound.UI_BUTTON_CLICK)
                    submit { openBlockListEditor(p, nbtKey, title) }
                }
            }

            setNextPage(getFirstSlot('>')) { _, hasNext ->
                buildItem(if (hasNext) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasNext) "§a下一页" else " "
                }
            }
            setPreviousPage(getFirstSlot('<')) { _, hasPrev ->
                buildItem(if (hasPrev) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasPrev) "§a上一页" else " "
                }
            }
        }
    }

    // ==================== NBT 编辑器 ====================

    private data class NbtEntry(val key: String, val data: ItemTagData)

    private fun openNbtEditor(player: Player, path: List<String>) {
        val item = player.inventory.itemInMainHand
        if (item.isAir()) { open(player); return }

        val rootTag = item.getItemTag()
        // 根据路径获取当前层级的tag
        var currentTag: ItemTag = rootTag
        for (p in path) {
            val child = currentTag[p]
            if (child != null && child.type == ItemTagType.COMPOUND) {
                currentTag = child.asCompound()
            } else {
                // 路径无效，回到根
                submit { openNbtEditor(player, emptyList()) }
                return
            }
        }

        val entries = currentTag.entries.map { NbtEntry(it.key, it.value) }
        val pathDisplay = if (path.isEmpty()) "NBT根目录" else "NBT: ${path.joinToString(".")}"

        player.openMenu<PageableChest<NbtEntry>>(pathDisplay) {
            rows(6)
            map(
                "#########",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "#RA<#>B##",
                "#########"
            )
            set('#', buildItem(XMaterial.GRAY_STAINED_GLASS_PANE) { name = " " })

            // R = 添加新键
            set('R', buildItem(XMaterial.LIME_DYE) {
                name = "§a添加新键"
                lore += "§7格式: key type value"
                lore += "§7类型: string/int/double/float"
                lore += "§7      long/short/byte/compound"
            }) {
                clicker.closeInventory()
                clicker.sendMessage("§7请输入: key type value")
                clicker.sendMessage("§7类型: string int double float long short byte compound")
                clicker.sendMessage("§7示例: myTag string hello")
                clicker.sendMessage("§7输入 cancel 取消")
                clicker.nextChatInTick(CHAT_TIMEOUT, { input ->
                    if (input.equals("cancel", true)) {
                        clicker.sendMessage("§c已取消")
                        submit { openNbtEditor(clicker, path) }
                        return@nextChatInTick
                    }
                    val parts = input.split(" ", limit = 3)
                    if (parts.size < 2) {
                        clicker.sendMessage("§c格式错误，需要至少: key type")
                        submit { openNbtEditor(clicker, path) }
                        return@nextChatInTick
                    }
                    val key = parts[0]
                    val typeName = parts[1].lowercase()
                    val value = if (parts.size > 2) parts[2] else ""

                    val it = clicker.inventory.itemInMainHand
                    if (it.isAir()) return@nextChatInTick
                    val tag = it.getItemTag()
                    val fullKey = if (path.isEmpty()) key else "${path.joinToString(".")}.$key"

                    try {
                        val nbtData: ItemTagData = when (typeName) {
                            "string" -> ItemTagData(value)
                            "int" -> ItemTagData(value.toInt())
                            "double" -> ItemTagData(value.toDouble())
                            "float" -> ItemTagData(value.toFloat())
                            "long" -> ItemTagData(value.toLong())
                            "short" -> ItemTagData(value.toShort())
                            "byte" -> ItemTagData(value.toByte())
                            "compound" -> ItemTag.empty()
                            else -> {
                                clicker.sendMessage("§c未知类型: $typeName")
                                submit { openNbtEditor(clicker, path) }
                                return@nextChatInTick
                            }
                        }
                        tag.putDeep(fullKey, nbtData)
                        tag.saveTo(it)
                        clicker.sendMessage("§a已添加 $key")
                    } catch (e: Exception) {
                        clicker.sendMessage("§c添加失败: ${e.message}")
                    }
                    submit { openNbtEditor(clicker, path) }
                }, {
                    clicker.sendMessage("§c输入超时")
                    submit { openNbtEditor(clicker, path) }
                }, {
                    clicker.sendMessage("§c已取消")
                    submit { openNbtEditor(clicker, path) }
                })
            }

            // A = 返回上级目录
            set('A', buildItem(if (path.isNotEmpty()) XMaterial.DARK_OAK_DOOR else XMaterial.GRAY_STAINED_GLASS_PANE) {
                name = if (path.isNotEmpty()) "§e返回上级" else " "
            }) {
                if (path.isNotEmpty()) {
                    submit { openNbtEditor(clicker, path.dropLast(1)) }
                }
            }

            // B = 返回主菜单
            set('B', buildItem(XMaterial.ARROW) {
                name = "§f返回主菜单"
            }) {
                submit { open(clicker) }
            }

            slotsBy('@')
            elements { entries }

            onGenerate { _, element, _, _ ->
                val typeLabel = element.data.type.name.lowercase()
                val isCompound = element.data.type == ItemTagType.COMPOUND
                val isList = element.data.type == ItemTagType.LIST

                val mat = when {
                    isCompound -> XMaterial.CHEST
                    isList -> XMaterial.BOOKSHELF
                    else -> XMaterial.MAP
                }

                buildItem(mat) {
                    name = "§e${element.key} §7($typeLabel)"
                    when {
                        isCompound -> {
                            lore += "§7包含 ${element.data.asCompound().size} 个键"
                            lore += ""
                            lore += "§a左键 §7进入"
                        }
                        isList -> {
                            lore += "§7包含 ${element.data.asList().size} 个元素"
                        }
                        else -> {
                            val valueStr = element.data.asString()
                            val display = if (valueStr.length > 50) valueStr.take(50) + "..." else valueStr
                            lore += "§7值: §f$display"
                            lore += ""
                            lore += "§a左键 §7修改值"
                        }
                    }
                    lore += "§c右键 §7删除"
                }
            }

            onClick { event, element ->
                val click = event.clickEvent()
                val p = event.clicker
                when {
                    click.isRightClick -> {
                        // 删除
                        val it = p.inventory.itemInMainHand
                        if (it.isAir()) return@onClick
                        val tag = it.getItemTag()
                        val fullKey = if (path.isEmpty()) element.key else "${path.joinToString(".")}.${element.key}"
                        tag.removeDeep(fullKey)
                        tag.saveTo(it)
                        playSound(p, XSound.UI_BUTTON_CLICK)
                        submit { openNbtEditor(p, path) }
                    }
                    click.isLeftClick && element.data.type == ItemTagType.COMPOUND -> {
                        // 进入子层级
                        submit { openNbtEditor(p, path + element.key) }
                    }
                    click.isLeftClick && element.data.type != ItemTagType.COMPOUND && element.data.type != ItemTagType.LIST -> {
                        // 修改基本类型值
                        p.closeInventory()
                        p.sendMessage("§7当前值: §f${element.data.asString()}")
                        p.sendMessage("§7请输入新值，输入 cancel 取消")
                        p.nextChatInTick(CHAT_TIMEOUT, { input ->
                            if (input.equals("cancel", true)) {
                                p.sendMessage("§c已取消")
                                submit { openNbtEditor(p, path) }
                                return@nextChatInTick
                            }
                            val it = p.inventory.itemInMainHand
                            if (it.isAir()) return@nextChatInTick
                            val tag = it.getItemTag()
                            val fullKey = if (path.isEmpty()) element.key else "${path.joinToString(".")}.${element.key}"
                            try {
                                val newData: ItemTagData = when (element.data.type) {
                                    ItemTagType.STRING -> ItemTagData(input)
                                    ItemTagType.INT -> ItemTagData(input.toInt())
                                    ItemTagType.DOUBLE -> ItemTagData(input.toDouble())
                                    ItemTagType.FLOAT -> ItemTagData(input.toFloat())
                                    ItemTagType.LONG -> ItemTagData(input.toLong())
                                    ItemTagType.SHORT -> ItemTagData(input.toShort())
                                    ItemTagType.BYTE -> ItemTagData(input.toByte())
                                    else -> ItemTagData(input)
                                }
                                tag.putDeep(fullKey, newData)
                                tag.saveTo(it)
                                p.sendMessage("§a值已修改")
                            } catch (e: Exception) {
                                p.sendMessage("§c修改失败: ${e.message}")
                            }
                            submit { openNbtEditor(p, path) }
                        }, {
                            p.sendMessage("§c输入超时")
                            submit { openNbtEditor(p, path) }
                        }, {
                            p.sendMessage("§c已取消")
                            submit { openNbtEditor(p, path) }
                        })
                    }
                }
            }

            setNextPage(getFirstSlot('>')) { _, hasNext ->
                buildItem(if (hasNext) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasNext) "§a下一页" else " "
                }
            }
            setPreviousPage(getFirstSlot('<')) { _, hasPrev ->
                buildItem(if (hasPrev) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasPrev) "§a上一页" else " "
                }
            }
        }
    }

    // ==================== 工具方法 ====================

    private fun getEnchantName(enchantment: Enchantment): String {
        return enchantment.key.key.replace("_", " ").replaceFirstChar { it.uppercase() }
    }

    private fun playSound(player: Player, sound: XSound) {
        if (RuItemSave.isSoundEnabled()) {
            sound.play(player)
        }
    }
}
