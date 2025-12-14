package com.esteban.paseosdeperros

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.esteban.paseosdeperros.databinding.ItemWalkHistoryBinding
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Adaptador reutilizable para mostrar una lista de paseos en un RecyclerView.
 * Es utilizado tanto en la pantalla de "Paseos Disponibles" como en el "Historial de Paseos".
 *
 * @param walks La lista inicial de paseos a mostrar.
 * @param onWalkClicked Lambda que se ejecuta al pulsar sobre la tarjeta de un paseo.
 * @param onChatClicked Lambda que se ejecuta al pulsar el botón de chat de un paseo.
 */
class WalkHistoryAdapter(
    private var walks: List<Paseo>,
    private val onWalkClicked: (Paseo) -> Unit,
    private val onChatClicked: (Paseo) -> Unit
) : RecyclerView.Adapter<WalkHistoryAdapter.WalkHistoryViewHolder>() {

    /**
     * Crea una nueva vista para un ítem de la lista, inflando su layout.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WalkHistoryViewHolder {
        val binding = ItemWalkHistoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return WalkHistoryViewHolder(binding)
    }

    /**
     * Vincula los datos de un paseo específico de la lista con una vista (ViewHolder).
     */
    override fun onBindViewHolder(holder: WalkHistoryViewHolder, position: Int) {
        val walk = walks[position]
        holder.bind(walk)
    }

    override fun getItemCount() = walks.size

    /**
     * Permite a la actividad actualizar la lista de paseos y notifica al adaptador para que se redibuje.
     */
    fun updateWalks(newWalks: List<Paseo>) {
        walks = newWalks
        notifyDataSetChanged()
    }

    /**
     * Clase interna que representa la vista de un único paseo en la lista.
     */
    inner class WalkHistoryViewHolder(private val binding: ItemWalkHistoryBinding) : RecyclerView.ViewHolder(binding.root) {
        
        /**
         * Rellena todos los componentes de la UI del ítem con los datos del objeto Paseo.
         */
        fun bind(walk: Paseo) {
            val sdf = SimpleDateFormat("dd MMMM, yyyy 'a las' HH:mm", Locale.getDefault())
            binding.walkDateTextView.text = walk.dateTime?.toDate()?.let { sdf.format(it) } ?: "Fecha no disponible"
            binding.walkDurationTextView.text = "${walk.durationMinutes} minutos"
            
            // Formatea el precio a la moneda local (Peso Chileno) sin decimales.
            val chileanLocale = Locale.Builder().setLanguage("es").setRegion("CL").build()
            val format = NumberFormat.getCurrencyInstance(chileanLocale)
            format.maximumFractionDigits = 0
            binding.walkPriceTextView.text = format.format(walk.price)

            binding.walkStatusTextView.text = walk.status

            // El botón de chat solo es visible si el paseo está en un estado que permite la comunicación.
            val isChatEnabled = walk.status == "Aceptado" || walk.status == "En Curso" || walk.status == "Completado" || walk.status == "Pagado"
            binding.chatButton.isVisible = isChatEnabled

            binding.chatButton.setOnClickListener {
                if (isChatEnabled) {
                    onChatClicked(walk)
                }
            }
            
            // La tarjeta completa es clickable para ver los detalles del paseo.
            binding.walkCardView.setOnClickListener {
                onWalkClicked(walk)
            }

            // Asigna un color distintivo al estado del paseo para una fácil identificación visual.
            when (walk.status) {
                "Aceptado", "En Curso" -> binding.walkStatusTextView.setBackgroundColor(Color.parseColor("#4CAF50")) // Verde
                "Completado", "Pagado" -> binding.walkStatusTextView.setBackgroundColor(Color.parseColor("#2196F3")) // Azul
                "Solicitado" -> binding.walkStatusTextView.setBackgroundColor(Color.parseColor("#FFC107")) // Amarillo
                "Rechazado" -> binding.walkStatusTextView.setBackgroundColor(Color.parseColor("#D32F2F")) // Rojo
            }
        }
    }
}