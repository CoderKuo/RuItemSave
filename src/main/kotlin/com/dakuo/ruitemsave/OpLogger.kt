package com.dakuo.ruitemsave

import taboolib.platform.BukkitPlugin
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object OpLogger {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss")
    private val fileDateFormat = SimpleDateFormat("yyyy-MM-dd")

    fun log(operator: String, action: String, detail: String) {
        if (!RuItemSave.config.getBoolean("log-enabled", true)) return
        val dir = File(BukkitPlugin.getInstance().dataFolder, "logs")
        dir.mkdirs()
        val today = fileDateFormat.format(Date())
        val file = File(dir, "$today.log")
        val time = dateFormat.format(Date())
        file.appendText("[$time] [$operator] $action $detail\n")
    }
}
