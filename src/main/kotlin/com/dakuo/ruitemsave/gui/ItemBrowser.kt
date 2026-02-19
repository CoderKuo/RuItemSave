package com.dakuo.ruitemsave.gui

import com.dakuo.ruitemsave.DataManager
import com.dakuo.ruitemsave.RuItemSave
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import taboolib.common.platform.function.submit
import taboolib.library.xseries.XMaterial
import taboolib.library.xseries.XSound
import taboolib.module.ui.openMenu
import taboolib.module.ui.type.Hopper
import taboolib.module.ui.type.PageableChest
import taboolib.platform.util.buildItem
import taboolib.platform.util.giveItem
import java.text.SimpleDateFormat
import java.util.*

object ItemBrowser {

    fun open(player: Player, group: String? = null, favOnly: Boolean = false) {
        val allItems = DataManager.getItems(group)
        val items = if (favOnly) {
            allItems.filter { (key, _) ->
                val parts = key.split(" ")
                DataManager.isFavorite(player.uniqueId, parts[0], parts[1])
            }
        } else allItems
        val sortedItems = items.entries.sortedByDescending { it.value.second }

        val title = "物品浏览" + (group?.let { " - $it" } ?: "") + (if (favOnly) " §e★" else "")
        player.openMenu<PageableChest<Map.Entry<String, Pair<ItemStack, Long>>>>(title) {
            rows(6)
            map(
                "GF#######",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "#@@@@@@@#",
                "###<#>###"
            )
            set('#', buildItem(XMaterial.GRAY_STAINED_GLASS_PANE) { name = " " })

            // G = 组选择按钮
            set('G', buildItem(XMaterial.BOOK) {
                name = "§e选择分组"
                lore += "§7当前: ${group ?: "全部"}"
                lore += "§7点击切换分组"
            }) {
                submit { openGroupSelector(clicker, group, favOnly) }
            }

            // F = 收藏筛选按钮
            set('F', buildItem(if (favOnly) XMaterial.GLOWSTONE_DUST else XMaterial.GUNPOWDER) {
                name = if (favOnly) "§e★ 仅看收藏" else "§7☆ 显示全部"
                lore += if (favOnly) "§7点击显示全部物品" else "§7点击仅显示收藏物品"
            }) {
                submit { open(clicker, group, !favOnly) }
            }

            slotsBy('@')
            elements { sortedItems }

            onGenerate { _, element, _, _ ->
                val (key, pair) = element
                val (item, time) = pair
                val groupAndName = key.split(" ")
                val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(Date(time))
                val isFav = DataManager.isFavorite(player.uniqueId, groupAndName[0], groupAndName[1])
                buildItem(item.clone()) {
                    lore += ""
                    lore += "§8────────────"
                    lore += "§7组: §f${groupAndName[0]}"
                    lore += "§7名: §f${groupAndName[1]}"
                    lore += "§7时间: §f$date"
                    if (isFav) lore += "§e★ 已收藏"
                    lore += ""
                    lore += "§a左键 §7获取物品"
                    lore += "§e右键 §7切换收藏"
                    lore += "§cShift+右键 §7删除物品"
                }
            }

            onClick { event, element ->
                val (key, _) = element
                val groupAndName = key.split(" ")
                val click = event.clickEvent()
                when {
                    click.isLeftClick && !click.isShiftClick -> {
                        val item = DataManager.getItem(groupAndName[0], groupAndName[1])
                        if (item != null) {
                            event.clicker.giveItem(item)
                            playSound(event.clicker, XSound.ENTITY_ITEM_PICKUP)
                            event.clicker.sendMessage(RuItemSave.msg("get-success"))
                        }
                    }
                    click.isRightClick && !click.isShiftClick -> {
                        val clicker = event.clicker
                        val uuid = clicker.uniqueId
                        if (DataManager.isFavorite(uuid, groupAndName[0], groupAndName[1])) {
                            DataManager.removeFavorite(uuid, groupAndName[0], groupAndName[1])
                            clicker.sendMessage(RuItemSave.msg("fav-remove", "group" to groupAndName[0], "name" to groupAndName[1]))
                        } else {
                            DataManager.addFavorite(uuid, groupAndName[0], groupAndName[1])
                            clicker.sendMessage(RuItemSave.msg("fav-add", "group" to groupAndName[0], "name" to groupAndName[1]))
                        }
                        playSound(clicker, XSound.UI_BUTTON_CLICK)
                        submit { open(clicker, group, favOnly) }
                    }
                    click.isRightClick && click.isShiftClick -> {
                        val clicker = event.clicker
                        submit { openDeleteConfirm(clicker, groupAndName[0], groupAndName[1], group, favOnly) }
                    }
                }
            }

            setNextPage(getFirstSlot('>')) { _, hasNext ->
                buildItem(if (hasNext) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasNext) "§a下一页" else "§7没有下一页"
                }
            }
            setPreviousPage(getFirstSlot('<')) { _, hasPrev ->
                buildItem(if (hasPrev) XMaterial.ARROW else XMaterial.GRAY_STAINED_GLASS_PANE) {
                    name = if (hasPrev) "§a上一页" else "§7已是第一页"
                }
            }
        }
    }

    private const val ALL_GROUP_KEY = "\u0000ALL"

    private fun openGroupSelector(player: Player, currentGroup: String?, favOnly: Boolean = false) {
        val groups = listOf(ALL_GROUP_KEY) + DataManager.getGroups().sorted().toList()
        player.openMenu<PageableChest<String>>("选择分组") {
            rows(3)
            map(
                "#########",
                "#@@@@@@@#",
                "###<#>###"
            )
            set('#', buildItem(XMaterial.GRAY_STAINED_GLASS_PANE) { name = " " })
            slotsBy('@')
            elements { groups }
            onGenerate { _, element, _, _ ->
                val isAll = element == ALL_GROUP_KEY
                buildItem(if (isAll) XMaterial.CHEST else XMaterial.CHEST_MINECART) {
                    name = if (isAll) "§e全部物品" else "§e$element"
                    if ((isAll && currentGroup == null) || element == currentGroup) {
                        lore += "§a▶ 当前选中"
                    }
                }
            }
            onClick { event, element ->
                val clicker = event.clicker
                val target = if (element == ALL_GROUP_KEY) null else element
                submit { open(clicker, target, favOnly) }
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

    private fun openDeleteConfirm(player: Player, group: String, name: String, returnGroup: String?, favOnly: Boolean = false) {
        player.openMenu<Hopper>("确认删除 $group $name") {
            map(" AXB ")
            set('X', buildItem(XMaterial.BARRIER) {
                this.name = "§c确认删除"
                lore += "§7$group $name"
            })
            set('A', buildItem(XMaterial.RED_WOOL) {
                this.name = "§c确认删除"
            }) {
                DataManager.delItem(group, name)
                clicker.sendMessage(RuItemSave.msg("del-success"))
                playSound(clicker, XSound.ENTITY_ITEM_BREAK)
                val p = clicker
                submit { open(p, returnGroup, favOnly) }
            }
            set('B', buildItem(XMaterial.GREEN_WOOL) {
                this.name = "§a取消"
            }) {
                val p = clicker
                submit { open(p, returnGroup, favOnly) }
            }
        }
    }

    private fun playSound(player: Player, sound: XSound) {
        if (RuItemSave.isSoundEnabled()) {
            sound.play(player)
        }
    }
}
