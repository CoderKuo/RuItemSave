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
}