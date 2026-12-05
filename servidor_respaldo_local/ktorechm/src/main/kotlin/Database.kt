package com.echm

import com.echm.database.DatabaseFactory
import io.ktor.server.application.*

fun Application.configuracionInicial() {
    DatabaseFactory.init()
}