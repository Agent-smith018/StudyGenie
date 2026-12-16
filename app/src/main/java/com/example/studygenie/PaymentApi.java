package com.example.studygenie;

import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.ProtocolException;
import java.net.URL;

import android.os.Handler;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class PaymentApi {

    public interface PaymentIntentCallback{
        void onSuccess(String clientSecret,String paymentIntentId);
        void onFailure(String errorMessage);
    }

    public static void createPaymentIntent(PaymentIntentCallback callback){

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            callback.onFailure("Please sign in before making a payment.");
            return;
        }
        // Obtain the Firebase ID token for backend authentication.
        user.getIdToken(false)
                .addOnSuccessListener(tokenResult -> {

                    String idToken = tokenResult.getToken();

                    // Stop if Firebase did not return an ID token.
                    if (idToken == null) {
                        callback.onFailure("Unable to authenticate your account.");
                        return;
                    }

                    // Perform the network request on a background thread.
                    new Thread(() -> {

                        HttpURLConnection connection = null;

                        try {
                            // Connect to the backend PaymentIntent endpoint.
                            URL url = new URL(
                                    BackendConfig.BASE_URL + "/create-payment-intent"
                            );

                            connection = (HttpURLConnection) url.openConnection();

                            connection.setRequestMethod("POST");

                            // Send the Firebase ID token for backend verification.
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

                            // The backend retrieves the cart itself.
                            try (OutputStream outputStream = connection.getOutputStream()) {
                                outputStream.write("{}".getBytes("UTF-8"));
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

                            // Process a successful PaymentIntent response.
                            if (responseCode >= 200 && responseCode < 300) {

                                JSONObject json = new JSONObject(response.toString());

                                String clientSecret = json.getString("clientSecret");
                                String paymentIntentId = json.getString("paymentIntentId");

                                // Log the amount returned by the backend for testing.
                                int amount = json.getInt("amount");
                                int itemCount = json.getInt("itemCount");

                                Log.d(
                                        "PAYMENT_API",
                                        "PaymentIntent created. Courses: "
                                                + itemCount
                                                + ", Amount in cents: "
                                                + amount
                                );

                                // Return the PaymentIntent details on the main thread.
                                new Handler(Looper.getMainLooper()).post(() ->
                                        callback.onSuccess(clientSecret, paymentIntentId)
                                );

                            } else {

                                // Extract the backend error message when available.
                                String errorMessage = "Backend error: HTTP " + responseCode;

                                try {
                                    JSONObject errorJson =
                                            new JSONObject(response.toString());

                                    errorMessage = errorJson.optString(
                                            "error",
                                            errorMessage
                                    );

                                } catch (Exception ignored) {
                                    // Keep the HTTP error message if the response is not JSON.
                                }

                                Log.e("PAYMENT_API", errorMessage);

                                String finalErrorMessage = errorMessage;

                                new Handler(Looper.getMainLooper()).post(() ->
                                        callback.onFailure(finalErrorMessage)
                                );
                            }

                        } catch (Exception e) {

                            Log.e(
                                    "PAYMENT_API",
                                    "PaymentIntent request failed",
                                    e
                            );

                            String errorMessage = e.getMessage() != null
                                    ? e.getMessage()
                                    : "Payment connection failed";

                            new Handler(Looper.getMainLooper()).post(() ->
                                    callback.onFailure(errorMessage)
                            );

                        } finally {

                            // Close the HTTP connection after processing the response.
                            if (connection != null) {
                                connection.disconnect();
                            }
                        }

                    }).start();

                })
                .addOnFailureListener(e -> {

                    // Handle Firebase token retrieval failures.
                    Log.e("PAYMENT_API", "Unable to retrieve Firebase ID token", e);

                    callback.onFailure("Unable to authenticate your account.");
                });
    }


}
