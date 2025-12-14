package com.esteban.paseosdeperros

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.esteban.paseosdeperros.databinding.ItemMascotaBinding

/**
 * Adaptador para el RecyclerView que muestra la lista de mascotas del usuario Dueño.
 * Se encarga de tomar la lista de objetos Mascota y convertirlos en elementos visuales en la lista.
 *
 * @param mascotas La lista de mascotas a mostrar.
 * @param onEdit Una función lambda que se ejecutará cuando el usuario pulse el botón de editar en una mascota.
 * @param onDelete Una función lambda que se ejecutará cuando el usuario pulse el botón de eliminar en una mascota.
 */
class MascotaAdapter(
    private val mascotas: MutableList<Mascota>,
    private val onEdit: (Mascota) -> Unit,
    private val onDelete: (Mascota) -> Unit
) : RecyclerView.Adapter<MascotaAdapter.MascotaViewHolder>() {

    /**
     * Se llama cuando el RecyclerView necesita una nueva vista (un nuevo ítem para la lista).
     * Infla el layout del ítem (item_mascota.xml) y crea una instancia del ViewHolder.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MascotaViewHolder {
        val binding = ItemMascotaBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return MascotaViewHolder(binding)
    }

    /**
     * Se llama para mostrar los datos en una vista específica.
     * Toma la mascota de la posición correspondiente y le pasa los datos al ViewHolder para que los "pinte" en la pantalla.
     */
    override fun onBindViewHolder(holder: MascotaViewHolder, position: Int) {
        val mascota = mascotas[position]
        holder.bind(mascota)
    }

    /**
     * Devuelve el número total de ítems en la lista.
     */
    override fun getItemCount() = mascotas.size

    /**
     * Permite a la actividad actualizar la lista de mascotas que muestra el adaptador.
     * Limpia la lista actual, añade las nuevas mascotas y notifica al RecyclerView que debe redibujarse.
     */
    fun updatePets(newMascotas: List<Mascota>) {
        mascotas.clear()
        mascotas.addAll(newMascotas)
        notifyDataSetChanged() // Refresca toda la lista. Para listas muy grandes, se podría usar DiffUtil.
    }

    /**
     * Clase interna que representa la vista de un único ítem en la lista.
     * Mantiene las referencias a las vistas (TextViews, Buttons, etc.) para evitar buscarlas repetidamente.
     */
    inner class MascotaViewHolder(private val binding: ItemMascotaBinding) : RecyclerView.ViewHolder(binding.root) {
        
        /**
         * Rellena las vistas del layout del ítem con los datos del objeto Mascota.
         */
        fun bind(mascota: Mascota) {
            binding.petNameTextView.text = mascota.name
            binding.petDetailsTextView.text = "${mascota.breed}, ${mascota.age} años"
            
            // Usa la librería Glide para cargar la imagen de la mascota desde su URL de forma eficiente.
            if (!mascota.photoUrl.isNullOrEmpty()) {
                Glide.with(binding.root.context)
                    .load(mascota.photoUrl)
                    .placeholder(R.drawable.ic_pets) // Imagen que se muestra mientras la foto real carga.
                    .error(R.drawable.ic_pets)       // Imagen que se muestra si la carga de la foto falla.
                    .into(binding.petPhotoImageView)
            } else {
                // Si no hay foto, se muestra una imagen por defecto.
                binding.petPhotoImageView.setImageResource(R.drawable.ic_pets)
            }

            // Asigna los callbacks a los botones, pasando el objeto Mascota correspondiente a esta fila.
            binding.editPetButton.setOnClickListener { onEdit(mascota) }
            binding.deletePetButton.setOnClickListener { onDelete(mascota) }
        }
    }
}