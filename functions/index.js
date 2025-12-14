const {onCall, HttpsError} = require("firebase-functions/v2/https");
const {onDocumentUpdated} = require("firebase-functions/v2/firestore");
const {setGlobalOptions} = require("firebase-functions/v2");
const {defineSecret} = require("firebase-functions/params");
const admin = require("firebase-admin");
const logger = require("firebase-functions/logger");

// --- Configuración Inicial ---
admin.initializeApp();
setGlobalOptions({region: "us-central1"});

// --- Definición de Secretos ---
const stripeSecretKey = defineSecret("SECRET_KEY_REAL");

const FIRESTORE_INCREMENT = admin.firestore.FieldValue.increment;
const WALKER_COMMISSION_RATE = 0.4; // 40% para el paseador
const APP_COMMISSION_RATE = 0.6;    // 60% para la app

// =================================================================
// FUNCIÓN 1: Crear un PaymentIntent de Stripe (Sintaxis v2)
// =================================================================
exports.createPaymentIntent = onCall({ secrets: [stripeSecretKey], enforceAppCheck: false }, async (request) => {
  const stripe = require("stripe")(stripeSecretKey.value());

  if (!request.auth) {
    logger.error("Usuario no autenticado intentó llamar a createPaymentIntent");
    throw new HttpsError("unauthenticated", "La función debe ser llamada por un usuario autenticado.");
  }

  const amount = request.data.amount;
  const userId = request.auth.uid;

  if (!amount || amount <= 0) {
    logger.error(`Llamada inválida con amount: ${amount}`);
    throw new HttpsError("invalid-argument", "La función debe ser llamada con un 'amount' numérico y positivo.");
  }

  try {
    let customer;
    const customerList = await stripe.customers.list({ email: request.auth.token.email, limit: 1 });
    if (customerList.data.length > 0) {
      customer = customerList.data[0];
    } else {
      customer = await stripe.customers.create({
        email: request.auth.token.email,
        metadata: { firebaseUID: userId },
      });
    }

    const ephemeralKey = await stripe.ephemeralKeys.create(
      { customer: customer.id },
      { apiVersion: '2022-11-15' } 
    );

    const paymentIntent = await stripe.paymentIntents.create({
      amount: amount,
      currency: "clp",
      customer: customer.id,
      automatic_payment_methods: { enabled: true },
    });

    return {
      paymentIntent: paymentIntent.client_secret,
      ephemeralKey: ephemeralKey.secret,
      customer: customer.id,
      publishableKey: "pk_test_51SZzAl2ETzrTBXU89xN7ZwXDbV6sqoELm3qKgd7ljUqOlYajseRFNRV6B7KjWReuBQZk2B8FFUT62XiaAx4BV5NQ00CDd2OBmt"
    };
  } catch (error) {
    logger.error("Error al crear PaymentIntent:", error);
    throw new HttpsError("internal", `No se pudo crear la sesión de pago: ${error.message}`);
  }
});

// =================================================================
// FUNCIÓN 2: Actualizar Balances cuando un Paseo es Pagado (Sintaxis v2)
// =================================================================
exports.updateBalancesOnWalkPaid = onDocumentUpdated("walks/{walkId}", async (event) => {
  const newValue = event.data.after.data();
  const previousValue = event.data.before.data();

  if (newValue.status === "Pagado" && previousValue.status !== "Pagado") {
    const walkerId = newValue.walkerId;
    const price = newValue.price;

    if (!walkerId || !price || price <= 0) {
      logger.error("Faltan datos (walkerId o price) para el paseo:", event.params.walkId);
      return;
    }

    try {
      const db = admin.firestore();
      const walkerRef = db.collection("users").doc(walkerId);
      const adminStatsRef = db.collection("admin").doc("stats");

      const walkerCommission = price * WALKER_COMMISSION_RATE;
      const appCommission = price * APP_COMMISSION_RATE;

      const batch = db.batch();
      batch.update(walkerRef, { balance: FIRESTORE_INCREMENT(walkerCommission) });
      batch.set(adminStatsRef, { totalRevenue: FIRESTORE_INCREMENT(appCommission) }, { merge: true });

      await batch.commit();

      logger.log(`Balances actualizados. Paseador: ${walkerCommission}, App: ${appCommission}`);
    } catch (error) {
      logger.error("Error al actualizar balances:", error);
    }
  }
});

// =================================================================
// FUNCIÓN 3: Eliminar un Usuario (SOLUCIÓN LÓGICA)
// =================================================================
exports.deleteUser = onCall(async (request) => {
  // 1. Barrera de Seguridad: Se verifica que el usuario que hace la llamada sea un administrador.
  if (request.auth.token.role !== 'admin') {
      logger.error("Intento no autorizado para eliminar usuario por: ", request.auth.uid);
      throw new HttpsError('permission-denied', 'Solo los administradores pueden eliminar usuarios.');
  }

  const uidToDelete = request.data.uid;
  if (!uidToDelete) {
      throw new HttpsError('invalid-argument', 'El UID del usuario a eliminar es requerido.');
  }

  try {
      // 2. Se elimina el usuario de Firebase Authentication.
      await admin.auth().deleteUser(uidToDelete);
      logger.log(`Usuario ${uidToDelete} eliminado de Authentication.`);

      // 3. Se elimina el documento del usuario de Firestore.
      await admin.firestore().collection('users').doc(uidToDelete).delete();
      logger.log(`Usuario ${uidToDelete} eliminado de Firestore.`);

      // 4. Se devuelve una respuesta de éxito a la aplicación.
      return { success: true, message: `Usuario ${uidToDelete} eliminado correctamente.` };
  } catch (error) {
      logger.error(`Fallo al eliminar el usuario ${uidToDelete}:`, error);
      // Si algo falla, se lanza un error que la app puede capturar.
      throw new HttpsError('internal', `Error al eliminar el usuario: ${error.message}`);
  }
});
