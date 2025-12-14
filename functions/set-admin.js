/**
 * Script de un solo uso para nombrar al primer administrador.
 * USO:
 * 1. Asegúrate de haber descargado el service-account-key.json en esta carpeta.
 * 2. Cambia el email de abajo por el del usuario que quieres que sea admin.
 * 3. Ejecuta desde la terminal, dentro de la carpeta 'functions': node set-admin.js
 */
const admin = require("firebase-admin");
const serviceAccount = require("./service-account-key.json");

// Inicializa la app de admin con las credenciales de la llave
admin.initializeApp({
  credential: admin.credential.cert(serviceAccount)
});

// --- ¡ATENCIÓN! CAMBIA ESTA LÍNEA POR TU EMAIL DE ADMINISTRADOR ---
const emailToMakeAdmin = "admin@gmail.com";
// ----------------------------------------------------------------

console.log(`Buscando usuario con el email: ${emailToMakeAdmin}...`);

// Busca al usuario por su email
admin.auth().getUserByEmail(emailToMakeAdmin)
  .then(user => {
    // Si lo encuentra, le asigna el Custom Claim { admin: true }
    console.log(`Usuario encontrado con UID: ${user.uid}. Asignando 'claim' de admin...`);
    return admin.auth().setCustomUserClaims(user.uid, { admin: true });
  })
  .then(() => {
    console.log(`\n¡ÉXITO! El usuario ${emailToMakeAdmin} ahora es un administrador.`);
    console.log("Puedes cerrar esta ventana.");
    process.exit(0); // Termina el script con éxito
  })
  .catch(error => {
    console.error("\n¡ERROR! No se pudo asignar el rol de admin:", error.message);
    console.error("Verifica que el email sea correcto y que el usuario exista en Firebase Authentication.");
    process.exit(1); // Termina el script con un error
  });
