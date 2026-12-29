package com.azzz.spw.listenbrainz

import com.xuncorp.spw.workshop.api.PluginContext
import com.xuncorp.spw.workshop.api.SpwPlugin
import com.xuncorp.spw.workshop.api.WorkshopApi

class MainPlugin(pluginContext: PluginContext) : SpwPlugin(pluginContext) {

    override fun start() {
        val controller = ScrobbleController()
        MainPlugin.controller = controller
        controller.start()
        WorkshopApi.ui.toast("ListenBrainz Scrobbler 已启动", WorkshopApi.Ui.ToastType.Success)
    }

    override fun stop() {
        MainPlugin.controller?.stop()
        MainPlugin.controller = null
    }

    companion object {
        /**
         * 供播放扩展点和配置按钮的静态入口访问当前控制器。
         */
        @JvmStatic
        var controller: ScrobbleController? = null

        @JvmStatic
        fun onTestConnection() {
            controller?.testConnection()
        }
    }
}
