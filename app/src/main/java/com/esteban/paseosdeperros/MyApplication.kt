package com.esteban.paseosdeperros

import android.app.Application
import com.esteban.paseosdeperros.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

// Clase de Aplicación personalizada para realizar inicializaciones globales.
class MyApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Se inicializa Firebase antes de usar cualquiera de sus servicios.
        FirebaseApp.initializeApp(this)

        // SOLUCIÓN DEFINITIVA: Se instala el proveedor de App Check correcto
        // dependiendo de si la aplicación está en modo de depuración o producción.
        val firebaseAppCheck = FirebaseAppCheck.getInstance()

        if (BuildConfig.DEBUG) {
            // MODO DEPURACIÓN: Se usa el proveedor de depuración.
            // Esto permite probar en emuladores y dispositivos físicos desde Android Studio.
            firebaseAppCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        } else {
            // MODO PRODUCCIÓN: Se usa el proveedor de Play Integrity.
            // Esto verifica que la app sea una versión auténtica de la Play Store.
            firebaseAppCheck.installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance()
            )
        }
    }
}