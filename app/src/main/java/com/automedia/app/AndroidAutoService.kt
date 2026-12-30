package com.automedia.app

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.model.Action
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.car.app.validation.HostValidator

class AndroidAutoService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        return if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }
    }

    override fun onCreateSession(): Session {
        return object : Session() {
            override fun onCreateScreen(intent: Intent): Screen {
                return AutoMediaCarScreen(carContext)
            }
        }
    }
}

class AutoMediaCarScreen(carContext: CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        return MessageTemplate.Builder("AutoMedia araç ekranı bağlantısı aktif.\nYouTube ve Web Tarayıcı için telefonunuzdaki AutoMedia uygulamasından başlatabilirsiniz.")
            .setTitle("AutoMedia")
            .addAction(
                Action.Builder()
                    .setTitle("Yenile")
                    .setOnClickListener { invalidate() }
                    .build()
            )
            .build()
    }
}
