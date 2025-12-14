package com.esteban.paseosdeperros

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.esteban.paseosdeperros.databinding.ItemVerificacionPaseadorBinding

/**
 * Adaptador para el RecyclerView del panel de administrador.
 * Muestra la lista de paseadores y proporciona los controles para su verificación.
 *
 * @param paseadores La lista de paseadores a mostrar.
 * @param onApprove Lambda que se ejecuta cuando el admin pulsa el botón "Aprobar".
 * @param onReject Lambda que se ejecuta cuando el admin pulsa el botón "Rechazar".
 * @param onViewDocument Lambda que se ejecuta cuando el admin pulsa "Ver Documento".
 */
class VerificacionPaseadorAdapter(
    private val paseadores: MutableList<Paseador>,
    private val onApprove: (Paseador) -> Unit,
    private val onReject: (Paseador) -> Unit,
    private val onViewDocument: (Paseador) -> Unit
) : RecyclerView.Adapter<VerificacionPaseadorAdapter.PaseadorViewHolder>() {

    /**
     * Crea una nueva vista para un ítem de la lista, inflando su layout.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PaseadorViewHolder {
        val binding = ItemVerificacionPaseadorBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return PaseadorViewHolder(binding)
    }

    /**
     * Vincula los datos de un paseador específico de la lista con una vista (ViewHolder).
     */
    override fun onBindViewHolder(holder: PaseadorViewHolder, position: Int) {
        val paseador = paseadores[position]
        holder.bind(paseador)
    }

    override fun getItemCount() = paseadores.size

    /**
     * Permite a la actividad actualizar la lista de paseadores y notifica al adaptador para que se redibuje.
     */
    fun updateWalkers(newPaseadores: List<Paseador>) {
        paseadores.clear()
        paseadores.addAll(newPaseadores)
        notifyDataSetChanged()
    }

    /**
     * Clase interna que representa la vista de un único paseador en la lista de verificación.
     */
    inner class PaseadorViewHolder(private val binding: ItemVerificacionPaseadorBinding) : RecyclerView.ViewHolder(binding.root) {
        
        /**
         * Rellena las vistas del layout con los datos del objeto Paseador y asigna las acciones a los botones.
         */
        fun bind(paseador: Paseador) {
            binding.walkerNameTextView.text = "${paseador.name} ${paseador.lastName}"
            binding.walkerEmailTextView.text = paseador.email

            // Se asignan los callbacks a los listeners de los botones, pasando el objeto Paseador de esta fila.
            binding.approveButton.setOnClickListener { onApprove(paseador) }
            binding.rejectButton.setOnClickListener { onReject(paseador) }
            binding.viewDocumentButton.setOnClickListener { onViewDocument(paseador) }
        }
    }
}