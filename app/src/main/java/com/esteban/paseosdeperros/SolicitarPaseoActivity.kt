package com.esteban.paseosdeperros

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import com.esteban.paseosdeperros.databinding.ActivitySolicitarPaseoBinding
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// Actividad donde los dueños de mascotas pueden solicitar un nuevo paseo.
class SolicitarPaseoActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySolicitarPaseoBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private val petList = mutableListOf<Mascota>()
    private val selectedDateTime = Calendar.getInstance()
    private var selectedDuration = 0

    private var isDateSelected = false
    private var isTimeSelected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySolicitarPaseoBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Solicitar Paseo"

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        setupViews()
        loadUserPets()
        setupChipPrices()
    }

    private fun setupViews() {
        binding.dateButton.setOnClickListener { openDatePicker() }
        binding.timeButton.setOnClickListener { openTimePicker() }
        binding.requestWalkButton.setOnClickListener { requestWalk() }
        setupDurationListeners()
    }

    // Asigna los precios a los chips dinámicamente usando el PriceCalculator.
    private fun setupChipPrices() {
        binding.chip30min.text = "30 min (${formatCurrency(PriceCalculator.calculate(30))})"
        binding.chip40min.text = "40 min (${formatCurrency(PriceCalculator.calculate(40))})"
        binding.chip50min.text = "50 min (${formatCurrency(PriceCalculator.calculate(50))})"
    }

    // Configura la lógica para la selección de duración, sincronizando los chips y el campo de texto.
    private fun setupDurationListeners() {
        binding.durationChipGroup.setOnCheckedStateChangeListener { group, checkedIds ->
            if (checkedIds.isNotEmpty()) {
                binding.durationEditText.text?.clear()
                selectedDuration = when (checkedIds.first()) {
                    R.id.chip30min -> 30
                    R.id.chip40min -> 40
                    R.id.chip50min -> 50
                    else -> 0
                }
                updatePrice()
            }
        }

        binding.durationEditText.addTextChangedListener {
            if (it.toString().isNotEmpty()) {
                binding.durationChipGroup.clearCheck()
                selectedDuration = it.toString().toIntOrNull() ?: 0
                updatePrice()
            } else {
                // Si el campo de texto se vacía, el precio se resetea.
                selectedDuration = 0
                updatePrice()
            }
        }
    }

    // Calcula y muestra el precio total en tiempo real.
    private fun updatePrice() {
        val totalPrice = PriceCalculator.calculate(selectedDuration)
        binding.priceTextView.text = "Precio Total: ${formatCurrency(totalPrice)}"
    }

    private fun openDatePicker() {
        val calendar = Calendar.getInstance()
        val datePickerDialog = DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                selectedDateTime.set(year, month, dayOfMonth)
                val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                binding.dateButton.text = sdf.format(selectedDateTime.time)
                isDateSelected = true
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )
        datePickerDialog.datePicker.minDate = System.currentTimeMillis()
        datePickerDialog.show()
    }

    private fun openTimePicker() {
        val calendar = Calendar.getInstance()
        val timePickerDialog = TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                selectedDateTime.set(Calendar.HOUR_OF_DAY, hourOfDay)
                selectedDateTime.set(Calendar.MINUTE, minute)
                val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
                binding.timeButton.text = sdf.format(selectedDateTime.time)
                isTimeSelected = true
            },
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            true
        )
        timePickerDialog.show()
    }

    private fun loadUserPets() {
        val userId = auth.currentUser?.uid ?: return
        db.collection("users").document(userId).collection("pets").get()
            .addOnSuccessListener { documents ->
                petList.clear()
                val petNames = mutableListOf<String>()
                for (document in documents) {
                    val pet = document.toObject(Mascota::class.java)
                    petList.add(pet)
                    petNames.add(pet.name)
                }
                val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, petNames)
                binding.petsAutoCompleteTextView.setAdapter(adapter)
            }
    }

    private fun requestWalk() {
        val selectedPetName = binding.petsAutoCompleteTextView.text.toString()
        val selectedPet = petList.find { it.name == selectedPetName }
        val totalPrice = PriceCalculator.calculate(selectedDuration)

        if (selectedPet == null) {
            Toast.makeText(this, "Por favor, seleccione una mascota", Toast.LENGTH_SHORT).show()
            return
        }
        if (!isDateSelected) {
            Toast.makeText(this, "Por favor, seleccione una fecha", Toast.LENGTH_SHORT).show()
            return
        }
        if (!isTimeSelected) {
            Toast.makeText(this, "Por favor, seleccione una hora", Toast.LENGTH_SHORT).show()
            return
        }
        if (selectedDuration <= 0) {
            Toast.makeText(this, "Por favor, seleccione una duración", Toast.LENGTH_SHORT).show()
            return
        }

        val newWalk = Paseo(
            ownerId = auth.currentUser!!.uid,
            dateTime = Timestamp(selectedDateTime.time),
            durationMinutes = selectedDuration,
            price = totalPrice,
            petIds = listOf(selectedPet.id),
            petDetails = listOf("${selectedPet.name} (${selectedPet.breed})"),
            status = "Solicitado"
        )

        binding.requestWalkButton.isEnabled = false

        db.collection("walks")
            .add(newWalk)
            .addOnSuccessListener { documentReference ->
                val walkId = documentReference.id
                db.collection("walks").document(walkId).update("id", walkId)
                    .addOnSuccessListener {
                        Toast.makeText(this, "Paseo solicitado con éxito", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Error al finalizar la solicitud: ${e.message}", Toast.LENGTH_LONG).show()
                        binding.requestWalkButton.isEnabled = true
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Error al solicitar el paseo: ${e.message}", Toast.LENGTH_SHORT).show()
                binding.requestWalkButton.isEnabled = true
            }
    }
    
    private fun formatCurrency(value: Double): String {
        val chileanLocale = Locale.Builder().setLanguage("es").setRegion("CL").build()
        val format = NumberFormat.getCurrencyInstance(chileanLocale)
        format.maximumFractionDigits = 0
        return format.format(value)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            onBackPressedDispatcher.onBackPressed()
            return true
        }
        return super.onOptionsItemSelected(item)
    }
}