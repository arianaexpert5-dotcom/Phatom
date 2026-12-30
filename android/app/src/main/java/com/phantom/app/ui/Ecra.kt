package com.phantom.app.ui

import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.*

class Ecra(context: Context, mapa: View) {
    val estado = texto(context, "Pronto", 18f, "#58A6FF")
    val detalhes = texto(context, "Ainda sem localização", 15f, "#E6EDF3")
    val botao = Button(context).apply { text = "Atualizar localização" }
    val protecao = Button(context).apply { text = "Ativar proteção automática" }
    val verErro = Button(context).apply { text = "Ver último erro" }
    val testarAlarme = Button(context).apply { text = "Testar som de alarme" }
    val enviar = Button(context).apply { text = "Enviar para o painel" }
    val raiz = FrameLayout(context).apply {
        fitsSystemWindows = true
        setBackgroundColor(Color.parseColor("#0D1117"))
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            addView(texto(context, "PHANTOM", 28f, "#FFFFFF"))
            addView(estado)
            addView(mapa, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(detalhes)
            addView(botao)
            addView(enviar)
            addView(protecao)
            addView(verErro)
            addView(testarAlarme)
        })
    }

    private fun texto(c: Context, t: String, tamanho: Float, cor: String) = TextView(c).apply {
        text = t
        textSize = tamanho
        setTextColor(Color.parseColor(cor))
        setPadding(0, 8, 0, 16)
    }
}
