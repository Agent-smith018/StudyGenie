package com.example.studygenie;

import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.stripe.android.paymentsheet.PaymentSheet;
import com.stripe.android.paymentsheet.PaymentSheetResult;

public class Checkout extends AppCompatActivity {

    Button btnPay;
    TextView tvCheckoutTitle;

    PaymentSheet paymentSheet;
    String paymentIntentId;

    boolean isCreatingPayment = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_checkout);


        btnPay = findViewById(R.id.btnPay);
        tvCheckoutTitle = findViewById(R.id.tvCheckoutTitle);

        paymentSheet = new PaymentSheet.Builder(this::onPaymentSheetResult).build(this);

        btnPay.setOnClickListener(v ->
                startPayment());
    }

    private void startPayment() {
        if (isCreatingPayment) {
            return;
        }

        isCreatingPayment = true;
        btnPay.setEnabled(false);
        btnPay.setText("Preparing payment...");

        // Retrieve the authenticated student's actual cart from the backend.
        // a Stripe PaymentIntent using the authenticated student's account.
        PaymentApi.createPaymentIntent(new PaymentApi.PaymentIntentCallback() {

            @Override
            public void onSuccess(String clientSecret, String paymentIntentId) {

                // Store the PaymentIntent ID for later payment verification.
                Checkout.this.paymentIntentId = paymentIntentId;

                isCreatingPayment = false;

                btnPay.setEnabled(true);
                btnPay.setText("Pay Now");

                Log.d(
                        "CHECKOUT",
                        "PaymentIntent created successfully: " + paymentIntentId
                );

                // Configure the Stripe PaymentSheet.
                PaymentSheet.Configuration configuration =
                        new PaymentSheet.Configuration("StudyGenie");

                // Open Stripe's secure payment interface.
                paymentSheet.presentWithPaymentIntent(
                        clientSecret,
                        configuration
                );
            }

            @Override
            public void onFailure(String errorMessage) {

                // Restore the button if payment creation fails.
                isCreatingPayment = false;

                btnPay.setEnabled(true);
                btnPay.setText("Pay Now");

                Log.e("CHECKOUT", "Payment creation failed: " + errorMessage);

                Toast.makeText(
                        Checkout.this,
                        errorMessage,
                        Toast.LENGTH_LONG
                ).show();
            }
        });


    }

    private void onPaymentSheetResult(PaymentSheetResult result) {
        // Check whether Stripe reports that the payment process completed.
        if (result instanceof PaymentSheetResult.Completed) {

            // Do not consider the order paid until the backend verifies it.
            if (paymentIntentId == null || paymentIntentId.isEmpty()) {

                Toast.makeText(
                        this,
                        "Payment ID is missing. Please contact support.",
                        Toast.LENGTH_LONG
                ).show();

                return;
            }

            // Prevent another payment attempt while verification is running.
            isCreatingPayment = true;

            btnPay.setEnabled(false);
            btnPay.setText("Verifying payment...");

            // Ask the backend to verify the PaymentIntent directly with Stripe.
            VerifyPaymentApi.verifyPayment(
                    paymentIntentId,
                    new VerifyPaymentApi.VerifyCallback() {

                        @Override
                        public void onSuccess(org.json.JSONObject response) {

                            isCreatingPayment = false;

                            btnPay.setEnabled(true);
                            btnPay.setText("Pay Now");

                            // Read the verification result returned by the backend.
                            boolean verified = response.optBoolean(
                                    "verified",
                                    false
                            );

                            if (verified) {

                                // Payment has been confirmed by the backend.
                                Log.d("CHECKOUT", "Payment successfully verified.");

                                // Update the button while the backend saves the order.
                                isCreatingPayment = true;
                                btnPay.setEnabled(false);
                                btnPay.setText("Saving order...");

                                // Save the order, create enrollment records and clear the cart.
                                OrderApi.createOrder(
                                        paymentIntentId,
                                        new OrderApi.OrderCallback() {

                                            @Override
                                            public void onSuccess(org.json.JSONObject orderResponse) {

                                                // Order creation and enrollment succeeded.
                                                isCreatingPayment = false;

                                                btnPay.setEnabled(true);
                                                btnPay.setText("Pay Now");

                                                String orderId = orderResponse.optString("orderId");
                                                double totalCad = orderResponse.optDouble("totalCad", 0);

                                                Log.d(
                                                        "CHECKOUT",
                                                        "Order saved successfully: " + orderId
                                                );

                                                Toast.makeText(
                                                        Checkout.this,
                                                        "Payment successful! Order saved. Total: CAD $"
                                                                + String.format(java.util.Locale.CANADA, "%.2f", totalCad),
                                                        Toast.LENGTH_LONG
                                                ).show();
                                            }

                                            @Override
                                            public void onFailure(String errorMessage) {

                                                // Restore the button if order creation fails.
                                                isCreatingPayment = false;

                                                btnPay.setEnabled(true);
                                                btnPay.setText("Pay Now");

                                                Log.e("CHECKOUT", "Order creation failed: " + errorMessage);

                                                Toast.makeText(
                                                        Checkout.this,
                                                        "Payment verified, but order saving failed: "
                                                                + errorMessage,
                                                        Toast.LENGTH_LONG
                                                ).show();
                                            }
                                        }
                                );

                            } else {

                                // Stripe did not confirm all verification conditions.
                                Toast.makeText(
                                        Checkout.this,
                                        "Payment could not be verified. Please contact support.",
                                        Toast.LENGTH_LONG
                                ).show();

                                Log.e(
                                        "CHECKOUT",
                                        "Payment verification returned false: "
                                                + response
                                );
                            }
                        }

                        @Override
                        public void onFailure(String errorMessage) {

                            // Restore the button after a verification error.
                            isCreatingPayment = false;

                            btnPay.setEnabled(true);
                            btnPay.setText("Pay Now");

                            Log.e(
                                    "CHECKOUT",
                                    "Verification error: " + errorMessage
                            );

                            Toast.makeText(
                                    Checkout.this,
                                    "Verification failed: " + errorMessage,
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    }
            );

        } else if (result instanceof PaymentSheetResult.Canceled) {

            // The student cancelled the Stripe payment process.
            Toast.makeText(
                    this,
                    "Payment canceled",
                    Toast.LENGTH_LONG
            ).show();

        } else if (result instanceof PaymentSheetResult.Failed) {

            // Log the payment failure for debugging.
            PaymentSheetResult.Failed failedResult =
                    (PaymentSheetResult.Failed) result;

            Log.e(
                    "CHECKOUT",
                    "PaymentSheet operation failed",
                    failedResult.getError()
            );

            Toast.makeText(
                    this,
                    "Payment failed",
                    Toast.LENGTH_LONG
            ).show();
        }
    }



}