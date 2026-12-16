package com.example.studygenie;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

// Communicates with the backend to verify Stripe payments.
public class VerifyPaymentApi {

    // Returns the payment verification result to Checkout.
    public interface VerifyCallback {
        void onSuccess(JSONObject response);
        void onFailure(String errorMessage);
    }

    // Sends the PaymentIntent ID to the authenticated backend.
    public static void verifyPayment(
            String paymentIntentId,
            VerifyCallback callback
    ) {

        // Get the currently authenticated Firebase user.
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            callback.onFailure("Please sign in first.");
            return;
        }

        // Retrieve the Firebase ID token.
        user.getIdToken(false)
                .addOnSuccessListener(tokenResult -> {

                    String idToken = tokenResult.getToken();

                    if (idToken == null) {
                        callback.onFailure("Unable to authenticate.");
                        return;
                    }

                    // Perform the HTTP request in a background thread.
                    new Thread(() -> {

                        HttpURLConnection connection = null;

                        try {
                            URL url = new URL(
                                    BackendConfig.BASE_URL + "/verify-payment"
                            );

                            connection = (HttpURLConnection) url.openConnection();
                            connection.setRequestMethod("POST");

                            // Authenticate the request with Firebase.
                            connection.setRequestProperty(
                                    "Authorization",
                                    "Bearer " + idToken
                            );

                            connection.setRequestProperty(
                                    "Content-Type",
                                    "application/json"
                            );

                            connection.setDoOutput(true);
                            connection.setConnectTimeout(15000);
                            connection.setReadTimeout(15000);

                            // Send the PaymentIntent ID to the backend.
                            JSONObject requestBody = new JSONObject();
                            requestBody.put("paymentIntentId", paymentIntentId);

                            try (OutputStream outputStream = connection.getOutputStream()) {
                                outputStream.write(
                                        requestBody.toString().getBytes("UTF-8")
                                );
                            }

                            // Read the HTTP response.
                            int responseCode = connection.getResponseCode();

                            InputStream inputStream =
                                    responseCode >= 200 && responseCode < 300
                                            ? connection.getInputStream()
                                            : connection.getErrorStream();

                            StringBuilder response = new StringBuilder();

                            if (inputStream != null) {
                                try (BufferedReader reader = new BufferedReader(
                                        new InputStreamReader(inputStream))) {

                                    String line;

                                    while ((line = reader.readLine()) != null) {
                                        response.append(line);
                                    }
                                }
                            }

                            // Handle a successful HTTP response.
                            if (responseCode >= 200 && responseCode < 300) {

                                JSONObject json =
                                        new JSONObject(response.toString());

                                new Handler(Looper.getMainLooper()).post(() ->
                                        callback.onSuccess(json)
                                );

                            } else {

                                // Extract the backend's error message.
                                String errorMessage =
                                        "Verification failed. HTTP " + responseCode;

                                try {
                                    JSONObject errorJson =
                                            new JSONObject(response.toString());

                                    errorMessage = errorJson.optString(
                                            "error",
                                            errorMessage
                                    );

                                } catch (Exception ignored) {
                                    // Keep the default error message.
                                }

                                String finalErrorMessage = errorMessage;

                                new Handler(Looper.getMainLooper()).post(() ->
                                        callback.onFailure(finalErrorMessage)
                                );
                            }

                        } catch (Exception e) {

                            Log.e(
                                    "VERIFY_PAYMENT",
                                    "Verification request failed",
                                    e
                            );

                            String errorMessage = e.getMessage() != null
                                    ? e.getMessage()
                                    : "Unable to connect to backend.";

                            new Handler(Looper.getMainLooper()).post(() ->
                                    callback.onFailure(errorMessage)
                            );

                        } finally {

                            // Close the connection after the request finishes.
                            if (connection != null) {
                                connection.disconnect();
                            }
                        }

                    }).start();

                })
                .addOnFailureListener(e -> {
                    Log.e("VERIFY_PAYMENT", "Firebase token error", e);
                    callback.onFailure("Unable to authenticate your account.");
                });
    }
}