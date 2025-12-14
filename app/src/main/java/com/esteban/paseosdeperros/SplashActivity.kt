package com.esteban.paseosdeperros

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

// Actividad de inicio que muestra el logo de la aplicación mientras se carga.
// Su única responsabilidad es mostrarse y luego redirigir a la pantalla de Login.
class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Instala la SplashScreen usando la API oficial de Android.
        // Esto debe hacerse antes de llamar a super.onCreate().
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        // Esta actividad no tiene una interfaz de usuario propia (layout).
        // La apariencia (ícono y fondo) se define en el tema 'Theme.App.Starting'
        // en el archivo themes.xml, lo que permite al sistema mostrarla muy rápido.

        // Inmediatamente después de que la pantalla de inicio se muestra,
        // se navega a la LoginActivity para que el usuario pueda iniciar sesión.
        val intent = Intent(this, LoginActivity::class.java)
        startActivity(intent)
        // Se llama a finish() para que el usuario no pueda volver a la SplashActivity
        // con el botón de "atrás".
        finish()
    }
}