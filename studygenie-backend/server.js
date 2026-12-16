
require("dotenv").config();

const express = require("express");
const Stripe = require("stripe");
const cors = require("cors");

// Import Firebase Admin initialization functions.
const {
    initializeApp,
    applicationDefault
} = require("firebase-admin/app");

// Import the Realtime Database service.
const {
    getDatabase
} = require("firebase-admin/database");

// Import Firebase Authentication to verify student ID tokens.
const {
    getAuth
} = require("firebase-admin/auth");

if (!process.env.STRIPE_SECRET_KEY) {
    throw new Error("STRIPE_SECRET_KEY is missing from environment variables");
}

const app = express();
const stripe = Stripe(process.env.STRIPE_SECRET_KEY);

// Initialize Firebase Admin using the service-account credentials
initializeApp({
    credential: applicationDefault(),

    // Connect to StudyGenie's existing Realtime Database.
    databaseURL: "https://studygenie-a8bb9-default-rtdb.firebaseio.com/"
});

// Get a reusable reference to the Realtime Database.
const database = getDatabase();

app.use(cors());
app.use(express.json());

// Middleware: verify that requests come from an authenticated Firebase student.
async function verifyFirebaseToken(req, res, next) {

    try {
        // Read the Bearer token from the Authorization header.
        const authHeader = req.headers.authorization;

        if (!authHeader || !authHeader.startsWith("Bearer ")) {
            return res.status(401).json({
                error: "Authentication token is required"
            });
        }

        // Extract the Firebase ID token.
        const idToken = authHeader.split("Bearer ")[1];

        // Verify the token with Firebase Authentication.
        const decodedToken = await getAuth().verifyIdToken(idToken);

        // Store the verified student's UID for the route to use.
        req.studentUid = decodedToken.uid;

        // Continue to the requested endpoint.
        next();

    } catch (error) {

        console.error("Authentication error:", error.message);

        return res.status(401).json({
            error: "Invalid or expired authentication token"
        });
    }
}


// Reads the student's cart and retrieves authoritative course prices.

app.get("/cart", verifyFirebaseToken, async (req, res) => {

    try {
        // Get the UID from the verified Firebase authentication token.
        const uid = req.studentUid;

        // Reference the authenticated student's cart in Firebase.
        const cartRef = database.ref(`carts/${uid}`);

        // Retrieve all items currently in the student's cart.
        const cartSnapshot = await cartRef.once("value");

        // Return an empty cart if no cart items exist.
        if (!cartSnapshot.exists()) {
            return res.status(200).json({
                items: [],
                totalCad: 0,
                itemCount: 0
            });
        }

        // Convert the Firebase snapshot into a JavaScript object.
        const cartData = cartSnapshot.val();

        const items = [];
        let totalCents = 0;

        // Loop through each course ID stored in the student's cart.
        for (const courseId of Object.keys(cartData)) {

            // Retrieve the original course record from Firebase.
            const courseSnapshot = await database
                .ref(`courses/${courseId}`)
                .once("value");

            // Skip courses that no longer exist.
            if (!courseSnapshot.exists()) {
                continue;
            }

            const course = courseSnapshot.val();

            // Read the authoritative course price, not the cart price.
            const priceCad = Number(course.priceCad);

            // Reject invalid or negative course prices.
            if (!Number.isFinite(priceCad) || priceCad < 0) {
                throw new Error(`Invalid price for course: ${courseId}`);
            }

            // Convert CAD dollars into cents for accurate calculations.
            const priceCents = Math.round(priceCad * 100);

            totalCents += priceCents;

            // Prepare the course information for the order.
            items.push({
                courseId: courseId,
                title: course.title || "",
                teacherName: course.teacherName || "",
                priceCad: priceCents / 100
            });
        }

        // Return the student's cart and calculated total.
        return res.status(200).json({
            items: items,
            totalCad: totalCents / 100,
            itemCount: items.length
        });

    } catch (error) {

        // Log errors on the backend without exposing sensitive information.
        console.error("Cart retrieval error:", error.message);

        return res.status(500).json({
            error: "Unable to retrieve student cart"
        });
    }
});

// Retrieve the authenticated student's cart using trusted Firebase course prices.
async function getStudentCart(uid) {

    // Read the student's cart from Realtime Database.
    const cartSnapshot = await database.ref(`carts/${uid}`).once("value");

    // Return an empty cart when the student has no courses.
    if (!cartSnapshot.exists()) {
        return {
            items: [],
            totalCents: 0,
            totalCad: 0,
            itemCount: 0
        };
    }

    const cartData = cartSnapshot.val();
    const items = [];
    let totalCents = 0;

    // Process each course ID stored in the student's cart.
    for (const courseId of Object.keys(cartData)) {

        // Retrieve the original course record, not the cart's stored price.
        const courseSnapshot = await database
            .ref(`courses/${courseId}`)
            .once("value");

        // Ignore a course that no longer exists.
        if (!courseSnapshot.exists()) {
            continue;
        }

        const course = courseSnapshot.val();
        const priceCad = Number(course.priceCad);
        const teacherId = course.teacherId;

        // Ensure every course belongs to a teacher.
        if (typeof teacherId !== "string" || !teacherId.trim()) {
            throw new Error(`Invalid teacher ID for course: ${courseId}`);
        }

        // Reject invalid or negative prices.
        if (!Number.isFinite(priceCad) || priceCad < 0) {
            throw new Error(`Invalid price for course: ${courseId}`);
        }

        // Convert the price into cents to avoid floating-point money errors.
        const priceCents = Math.round(priceCad * 100);

        totalCents += priceCents;

        // Store the trusted course details for the payment/order workflow.
        items.push({
            courseId: courseId,
            title: course.title || "",
            teacherId: teacherId,
            teacherName: course.teacherName || "",
            priceCad: priceCents / 100
        });
    }

    return {
        items: items,
        totalCents: totalCents,
        totalCad: totalCents / 100,
        itemCount: items.length
    };
}


// Test endpoint
app.get("/", (req, res) => {
    res.send("StudyGenie Payment Backend is running!");
});


// Create a Stripe PaymentIntent using the authenticated student's actual cart.
app.post("/create-payment-intent", verifyFirebaseToken, async (req, res) => {

    try {
        // Use the UID verified by Firebase Authentication.
        const uid = req.studentUid;

        // Retrieve the cart and authoritative course prices from Firebase.
        const cart = await getStudentCart(uid);

        // Do not create a payment for an empty cart.
        if (cart.itemCount === 0 || cart.totalCents <= 0) {
            return res.status(400).json({
                error: "Your cart is empty or has no payable courses"
            });
        }

        // Stripe requires a positive amount of at least 50 cents for CAD.
        if (cart.totalCents < 50) {
            return res.status(400).json({
                error: "The cart total is below the minimum payment amount"
            });
        }

        // Create the PaymentIntent using the server-calculated total.
        const paymentIntent = await stripe.paymentIntents.create({
            amount: cart.totalCents,
            currency: "cad",

            // Enable payment methods supported by the Stripe configuration.
            automatic_payment_methods: {
                enabled: true
            },

            // Attach identifiers for later payment verification and order creation.
            metadata: {
                studentUid: uid,
                itemCount: String(cart.itemCount),
                amountCents: String(cart.totalCents)
            }
        });

        // Return the PaymentSheet secret and payment details to Android.
        return res.status(200).json({
            clientSecret: paymentIntent.client_secret,
            paymentIntentId: paymentIntent.id,
            amount: cart.totalCents,
            totalCad: cart.totalCad,
            itemCount: cart.itemCount
        });

    } catch (error) {

        // Log the error on the backend without exposing secret information.
        console.error("Stripe PaymentIntent creation error:", error.message);

        return res.status(500).json({
            error: "Unable to create payment intent"
        });
    }
});

// Verify a Stripe payment belonging to the authenticated student.
app.post("/verify-payment", verifyFirebaseToken, async (req, res) => {

    try {
        // Get the authenticated student's UID.
        const uid = req.studentUid;

        // Read the PaymentIntent ID sent by Android.
        const { paymentIntentId } = req.body;

        // Validate the PaymentIntent ID.
        if (
            typeof paymentIntentId !== "string" ||
            !paymentIntentId.startsWith("pi_")
        ) {
            return res.status(400).json({
                verified: false,
                error: "A valid PaymentIntent ID is required"
            });
        }

        // Retrieve the actual PaymentIntent directly from Stripe.
        const paymentIntent = await stripe.paymentIntents.retrieve(
            paymentIntentId
        );

        // Retrieve trusted metadata saved when the payment was created.
        const paymentStudentUid = paymentIntent.metadata.studentUid;
        const expectedAmount = Number(paymentIntent.metadata.amountCents);

        // Check that the payment belongs to the authenticated student.
        const belongsToStudent = paymentStudentUid === uid;

        // Check that the received amount matches the original amount.
        const amountMatches =
            Number.isSafeInteger(expectedAmount) &&
            paymentIntent.amount === expectedAmount &&
            paymentIntent.amount_received === expectedAmount;

        // Verify payment status, currency, ownership and amount.
        const isVerified =
            paymentIntent.status === "succeeded" &&
            paymentIntent.currency === "cad" &&
            belongsToStudent &&
            amountMatches;

        // Return the verification result to Android.
        return res.status(200).json({
            verified: isVerified,
            paymentIntentId: paymentIntent.id,
            status: paymentIntent.status,
            amount: paymentIntent.amount,
            currency: paymentIntent.currency
        });

    } catch (error) {

        // Log the error without exposing sensitive information.
        console.error("Payment verification error:", error.message);

        return res.status(500).json({
            verified: false,
            error: "Unable to verify payment"
        });
    }
});


// Save a verified payment as an order and enroll the student.
app.post("/create-order", verifyFirebaseToken, async (req, res) => {

    try {
        // Get the authenticated student's UID.
        const uid = req.studentUid;

        // Read the PaymentIntent ID sent by Android.
        const { paymentIntentId } = req.body;

        // Validate the PaymentIntent ID.
        if (
            typeof paymentIntentId !== "string" ||
            !paymentIntentId.startsWith("pi_")
        ) {
            return res.status(400).json({
                success: false,
                error: "A valid PaymentIntent ID is required"
            });
        }

        // Retrieve the actual payment directly from Stripe.
        const paymentIntent = await stripe.paymentIntents.retrieve(
            paymentIntentId
        );

        // Read the trusted metadata saved during payment creation.
        const expectedUid = paymentIntent.metadata.studentUid;
        const expectedAmount = Number(paymentIntent.metadata.amountCents);

        // Verify the payment belongs to the authenticated student.
        const belongsToStudent = expectedUid === uid;

        // Verify the amount and currency.
        const amountMatches =
            Number.isSafeInteger(expectedAmount) &&
            paymentIntent.amount === expectedAmount &&
            paymentIntent.amount_received === expectedAmount;

        const paymentIsValid =
            paymentIntent.status === "succeeded" &&
            paymentIntent.currency === "cad" &&
            belongsToStudent &&
            amountMatches;

        // Never save an order if Stripe verification fails.
        if (!paymentIsValid) {
            return res.status(400).json({
                success: false,
                error: "Payment verification failed"
            });
        }

        // Retrieve the student's current cart using trusted course prices.
        const cart = await getStudentCart(uid);

        // Ensure the cart still matches the amount originally paid.
        if (
            cart.itemCount !== Number(paymentIntent.metadata.itemCount) ||
            cart.totalCents !== expectedAmount
        ) {
            return res.status(409).json({
                success: false,
                error: "Cart has changed since payment creation. Order requires review."
            });
        }

        // Use the Stripe PaymentIntent ID as a deterministic order ID.
        // This prevents duplicate orders for the same payment.
        const orderId = paymentIntent.id;

        // Prepare the course items for the order.
        const orderItems = {};

        for (const item of cart.items) {
            orderItems[item.courseId] = {
                courseId: item.courseId,
                title: item.title,
                teacherId: item.teacherId,
                teacherName: item.teacherName,
                priceCad: item.priceCad
            };
        }

        // Build the order record.
        const order = {
            orderId: orderId,
            paymentIntentId: paymentIntent.id,
            totalCad: expectedAmount / 100,
            currency: "CAD",
            status: "paid",
            items: orderItems,
            createdAt: Date.now()
        };

        // Save the order using a Firebase transaction.
        const orderRef = database.ref(`orders/${uid}/${orderId}`);

        const transactionResult = await orderRef.transaction(
            (currentOrder) => {

                // Keep an existing order instead of creating a duplicate.
                if (currentOrder !== null) {
                    return;
                }

                return order;
            }
        );

        // Confirm that an order now exists.
        const savedOrder = transactionResult.snapshot.val();

        if (!savedOrder) {
            throw new Error("Unable to save order");
        }

        // Verify that the existing order belongs to this payment.
        if (savedOrder.paymentIntentId !== paymentIntent.id) {
            throw new Error("Existing order does not match payment");
        }

        // Retrieve the student's name for the teacher sales records.
        const studentSnapshot = await database
            .ref(`users/${uid}/name`)
            .once("value");

        const studentName = studentSnapshot.val() || "Unknown Student";


        // Prepare enrollment records for every purchased course.
        const updates = {};

        for (const item of cart.items) {

            updates[
                `enrollments/${uid}/${item.courseId}`
            ] = {
                courseId: item.courseId,
                orderId: orderId,
                enrolledAt: savedOrder.createdAt,
                status: "active"
            };

            // Create an individual sales record for the course's teacher.
                updates[
                    `teacherSales/${item.teacherId}/${orderId}/${item.courseId}`
                ] = {
                    orderId: orderId,
                    courseId: item.courseId,
                    courseTitle: item.title,
                    teacherId: item.teacherId,
                    studentUid: uid,
                    studentName: studentName,
                    priceCad: item.priceCad,
                    createdAt: savedOrder.createdAt
                };
        }

        // Clear the cart only after the order has been saved.
        updates[`carts/${uid}`] = null;

        // Apply enrollment creation and cart clearing together.
        await database.ref().update(updates);

        // Return the saved order information to Android.
        return res.status(200).json({
            success: true,
            orderId: orderId,
            totalCad: expectedAmount / 100,
            itemCount: cart.itemCount,
            message: "Order saved and enrollment created successfully"
        });

    } catch (error) {

        // Log backend errors for debugging.
        console.error("Order creation error:", error.message);

        return res.status(500).json({
            success: false,
            error: "Unable to save order"
        });
    }
});


// Start server
const PORT = process.env.PORT || 4242;

app.listen(PORT, () => {
    console.log(`StudyGenie backend running on port ${PORT}`);
});
