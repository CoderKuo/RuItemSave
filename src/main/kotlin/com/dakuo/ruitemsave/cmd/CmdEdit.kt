package com.dakuo.ruitemsave.cmd

import com.dakuo.ruitemsave.RuItemSave
import com.dakuo.ruitemsave.gui.ItemEditor
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import org.bukkit.entity.Player
import taboolib.common.platform.ProxyPlayer
import taboolib.common.platform.command.subCommand
import taboolib.module.chat.ComponentText
import taboolib.module.chat.Components
import taboolib.module.chat.StandardColors
import taboolib.module.chat.impl.DefaultComponent
import taboolib.module.nms.*
import taboolib.platform.util.isAir

object CmdEdit {

    val toStringCmd = subCommand {
        exec<ProxyPlayer> {
            val item = sender.cast<Player>().inventory.itemInMainHand
            if (item.isAir()) {
                sender.sendMessage(RuItemSave.msg("no-item"))
                return@exec
            }
            val serializeTag = serializeTagToComponent(item.getItemTag())
            sender.sendMessage("§7§m------------------------------§f§l[§a§lNBT信息§f§l]§7§m-------------------------------")
            serializeTag.sendTo(sender)
            sender.sendMessage("§7§m----------------------------------------------------------------------")
        }
    }

    val edit = subCommand {
        exec<ProxyPlayer> {
            val player = sender.cast<Player>()
            ItemEditor.open(player)
        }
    }

    // ==================== NBT 序列化工具 ====================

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
