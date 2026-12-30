package com.phantom.app

import android.app.Application
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class Aplicacao : Application() {
    override fun onCreate() {
        super.onCreate()
        val anterior = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, erro ->
            try {
                val escritor = StringWriter()
                erro.printStackTrace(PrintWriter(escritor))
                File(filesDir, "ultimo_erro.txt").writeText(escritor.toString())
            } catch (e: Exception) {}
            anterior?.uncaughtException(thread, erro)
        }
    }
}
