package com.dakuo.ruitemsave.cmd

import com.dakuo.rulib.common.cmd.reload.reload
import taboolib.common.platform.command.*
import taboolib.expansion.createHelper

@CommandHeader("ruitemsave", ["itemsave", "is"], permission = "ruitemsave.use")
object CmdHandler {

    @CommandBody
    val main = mainCommand { createHelper() }

    @CommandBody(permission = "ruitemsave.admin")
    val reload = subCommand { reload() }

    // 物品操作
    @CommandBody
    val save = CmdItem.save

    @CommandBody
    val get = CmdItem.get

    @CommandBody
    val del = CmdItem.del

    @CommandBody(permission = "ruitemsave.admin")
    val rename = CmdItem.rename

    @CommandBody(permission = "ruitemsave.admin")
    val move = CmdItem.move

    @CommandBody
    val fav = CmdItem.fav

    @CommandBody(permission = "ruitemsave.admin")
    val give = CmdItem.give

    // 浏览与数据
    @CommandBody
    val gui = CmdData.gui

    @CommandBody
    val list = CmdData.list

    @CommandBody(permission = "ruitemsave.admin")
    val info = CmdData.info

    @CommandBody(permission = "ruitemsave.admin")
    val export = CmdData.export

    @CommandBody(permission = "ruitemsave.admin")
    val `import` = CmdData.importCmd

    @CommandBody(permission = "ruitemsave.admin")
    val migrate = CmdData.migrate

    // 编辑
    @CommandBody
    val edit = CmdEdit.edit

    @CommandBody
    val toString = CmdEdit.toStringCmd
}
