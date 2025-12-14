package com.esteban.paseosdeperros

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.esteban.paseosdeperros.databinding.ItemUserManagementBinding

/**
 * Adaptador para la lista de la pantalla de "Gestión de Usuarios" del admin.
 * Muestra todos los usuarios de la plataforma y proporciona un botón para eliminarlos.
 */
class UserManagementAdapter(
    private val users: MutableList<Paseador>,
    private val onDeleteClicked: (Paseador) -> Unit
) : RecyclerView.Adapter<UserManagementAdapter.UserViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder {
        val binding = ItemUserManagementBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return UserViewHolder(binding)
    }

    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        holder.bind(users[position])
    }

    override fun getItemCount() = users.size

    fun updateUserList(newUsers: List<Paseador>) {
        users.clear()
        users.addAll(newUsers)
        notifyDataSetChanged()
    }

    /**
     * Representa la vista de un único usuario en la lista de gestión.
     */
    inner class UserViewHolder(private val binding: ItemUserManagementBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(user: Paseador) {
            binding.userNameTextView.text = "${user.name} ${user.lastName}"
            binding.userEmailTextView.text = user.email
            binding.userRoleTextView.text = user.role

            // Cambia el color del chip de rol para una identificación visual rápida.
            when (user.role) {
                "Admin" -> binding.userRoleTextView.setBackgroundColor(Color.parseColor("#C62828")) // Rojo
                "Paseador" -> binding.userRoleTextView.setBackgroundColor(Color.parseColor("#2196F3")) // Azul
                "Dueño" -> binding.userRoleTextView.setBackgroundColor(Color.parseColor("#4CAF50")) // Verde
            }

            // OJO, YO DEL FUTURO: Lee el comentario en la actividad antes de modificar esto.
            // Este botón solo inicia el borrado en la base de datos, no en el sistema de autenticación.
            binding.deleteUserButton.setOnClickListener { onDeleteClicked(user) }
        }
    }
}