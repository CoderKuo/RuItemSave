package com.dakuo.ruitemsave

import com.dakuo.rulib.common.cmd.reload.Reload
import taboolib.common.platform.Platform
import taboolib.common.platform.Plugin
import taboolib.common.platform.function.info
import taboolib.module.configuration.Config
import taboolib.module.configuration.Configuration
import taboolib.module.metrics.Metrics
import taboolib.module.metrics.charts.SimplePie
import taboolib.platform.BukkitPlugin

object RuItemSave : Plugin() {

    @Config
    @Reload
    lateinit var config: Configuration

    override fun onEnable() {

        val metrics = Metrics(24212, BukkitPlugin.getInstance().description.version, Platform.BUKKIT)
        metrics.addCustomChart(SimplePie("item_amount") {
            DataManager.getItems().size.toString()
        })

        info("Successfully running RuItemSave!")
    }

    fun msg(key: String, vararg args: Pair<String, Any?>): String {
        var template = config.getString("messages.$key") ?: key
        args.forEach { (k, v) ->
            template = template.replace("{$k}", v?.toString() ?: "")
        }
        return template
    }

    fun getPageSize(): Int = config.getInt("page-size", 10)
    fun getMaxGroupLength(): Int = config.getInt("max-group-length", 20)
    fun getMaxNameLength(): Int = config.getInt("max-name-length", 30)
    fun isSoundEnabled(): Boolean = config.getBoolean("sound-enabled", true)
}
