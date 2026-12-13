
require("dotenv").config();

const express = require("express");
const Stripe = require("stripe");
const cors = require("cors");

if (!process.env.STRIPE_SECRET_KEY) {
    throw new Error("STRIPE_SECRET_KEY is missing from environment variables");
}

const app = express();
const stripe = Stripe(process.env.STRIPE_SECRET_KEY);


app.use(cors());
app.use(express.json());

// Test endpoint
app.get("/", (req, res) => {
    res.send("StudyGenie Payment Backend is running!");
});

// Create Stripe PaymentIntent
app.post("/create-payment-intent", async (req, res) => {

    try {
        // Fixed test amount: CAD $10.00
        const paymentIntent = await stripe.paymentIntents.create({
            amount: 1000,
            currency: "cad",
            automatic_payment_methods: {
                enabled: true
            }
        });

        res.status(200).json({
            clientSecret: paymentIntent.client_secret
        });

    } catch (error) {
        console.error("Stripe error:", error.message);

        res.status(500).json({
            error: "Unable to create payment intent"
        });
    }
});

// Start server
const PORT = process.env.PORT || 4242;

app.listen(PORT, () => {
    console.log(`StudyGenie backend running on port ${PORT}`);
});
