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

// Handles requests to save a verified payment as a student order.
public class OrderApi {

    // Callback for returning the order creation result to Checkout.
    public interface OrderCallback {
        void onSuccess(JSONObject response);
        void onFailure(String errorMessage);
    }

    // Ask the backend to save the order for the authenticated student.
    public static void createOrder(
            String paymentIntentId,
            OrderCallback callback
    ) {

        // Get the currently signed-in Firebase student.
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            callback.onFailure("Please sign in before creating an order.");
            return;
        }

        // Obtain the Firebase ID token for backend authentication.
        user.getIdToken(false)
                .addOnSuccessListener(tokenResult -> {

                    String idToken = tokenResult.getToken();

                    if (idToken == null) {
                        callback.onFailure("Unable to authenticate your account.");
                        return;
                    }

                    // Perform the network request on a background thread.
                    new Thread(() -> {

                        HttpURLConnection connection = null;

                        try {
                            // Connect to the backend order endpoint.
                            URL url = new URL(
                                    BackendConfig.BASE_URL + "/create-order"
                            );

                            connection = (HttpURLConnection) url.openConnection();
                            connection.setRequestMethod("POST");

                            // Authenticate the request using Firebase.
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

                            // Send the Stripe PaymentIntent ID.
                            JSONObject requestBody = new JSONObject();
                            requestBody.put("paymentIntentId", paymentIntentId);

                            try (OutputStream outputStream = connection.getOutputStream()) {
                                outputStream.write(
                                        requestBody.toString().getBytes("UTF-8")
                                );
                            }

                            // Read the backend response.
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

                            if (responseCode >= 200 && responseCode < 300) {

                                // Parse the successfully created order response.
                                JSONObject json = new JSONObject(response.toString());

                                new Handler(Looper.getMainLooper()).post(() ->
                                        callback.onSuccess(json)
                                );

                            } else {

                                // Extract the backend error message.
                                String errorMessage =
                                        "Order creation failed. HTTP " + responseCode;

                                try {
                                    JSONObject errorJson =
                                            new JSONObject(response.toString());

                                    errorMessage = errorJson.optString(
                                            "error",
                                            errorMessage
                                    );

                                } catch (Exception ignored) {
                                    // Keep the default HTTP error message.
                                }

                                String finalErrorMessage = errorMessage;

                                Log.e("ORDER_API", finalErrorMessage);

                                new Handler(Looper.getMainLooper()).post(() ->
                                        callback.onFailure(finalErrorMessage)
                                );
                            }

                        } catch (Exception e) {

                            Log.e("ORDER_API", "Order request failed", e);

                            String errorMessage = e.getMessage() != null
                                    ? e.getMessage()
                                    : "Unable to connect to the backend.";

                            new Handler(Looper.getMainLooper()).post(() ->
                                    callback.onFailure(errorMessage)
                            );

                        } finally {

                            // Close the connection after processing the response.
                            if (connection != null) {
                                connection.disconnect();
                            }
                        }

                    }).start();

                })
                .addOnFailureListener(e -> {

                    Log.e("ORDER_API", "Firebase authentication failed", e);

                    callback.onFailure("Unable to authenticate your account.");
                });
    }
}