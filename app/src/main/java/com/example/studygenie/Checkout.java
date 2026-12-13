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

        //This calls the backend API
        PaymentApi.createPaymentIntent(new PaymentApi.PaymentIntentCallback(){

            @Override
            public void onSuccess(String clientSecret) {
                Log.d(
                        "STRIPE_TEST",
                        "PaymentIntent received successfully"
                );

                isCreatingPayment = false;
                btnPay.setEnabled(true);
                btnPay.setText("Pay Now");

                PaymentSheet.Configuration configuration = new PaymentSheet.Configuration.Builder("StudyGenie").build();

                paymentSheet.presentWithPaymentIntent(clientSecret, configuration);
            }
            @Override
            public void onFailure(String errorMessage) {
                isCreatingPayment = false;
                btnPay.setEnabled(true);
                btnPay.setText("Pay Now");

                Toast.makeText(Checkout.this, errorMessage, Toast.LENGTH_LONG).show();
            }

        });

    }

    private void onPaymentSheetResult(PaymentSheetResult result) {
        if (result instanceof PaymentSheetResult.Completed) {

            Toast.makeText(this, "Payment completed", Toast.LENGTH_LONG).show();

        } else if (result instanceof PaymentSheetResult.Canceled) {

            Toast.makeText(this, "Payment canceled", Toast.LENGTH_LONG).show();

        }else if (result instanceof PaymentSheetResult.Failed) {
            Log.e("CHECKOUT", "PaymentSheet operation failed");

            Toast.makeText(this, "Payment failed", Toast.LENGTH_LONG).show();

        }
    }




}