
package com.example.studygenie;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GetTokenResult;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class CartApi {

    // Callback interface: returns the retrieved cart or an error.
    public interface CartCallback {
        void onSuccess(JSONObject cartData);
        void onFailure(String errorMessage);
    }

    // Retrieves the authenticated student's cart from the backend.
    public static void getCart(CartCallback callback) {

        // Get the currently signed-in Firebase user.
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        // Stop if nobody is signed in.
        if (user == null) {
            callback.onFailure("Student is not authenticated");
            return;
        }

        // Request a Firebase ID token to prove the student's identity.
        user.getIdToken(false)
                .addOnSuccessListener(tokenResult -> {

                    // Extract the Firebase ID token.
                    String idToken = tokenResult.getToken();

                    if (idToken == null) {
                        callback.onFailure("Unable to obtain authentication token");
                        return;
                    }

                    // Perform the backend request on a background thread.
                    new Thread(() -> {

                        HttpURLConnection connection = null;

                        try {
                            // Connect to the authenticated cart endpoint.
                            URL url = new URL(
                                    BackendConfig.BASE_URL + "/cart"
                            );

                            connection = (HttpURLConnection) url.openConnection();

                            connection.setRequestMethod("GET");

                            // Send the Firebase ID token for authentication.
                            connection.setRequestProperty(
                                    "Authorization",
                                    "Bearer " + idToken
                            );

                            connection.setConnectTimeout(15000);
                            connection.setReadTimeout(15000);

                            // Read the backend response.
                            int responseCode = connection.getResponseCode();

                            InputStream inputStream =
                                    responseCode >= 200 && responseCode < 300
                                            ? connection.getInputStream()
                                            : connection.getErrorStream();

                            StringBuilder response = new StringBuilder();

                            try (BufferedReader reader = new BufferedReader(
                                    new InputStreamReader(inputStream))) {

                                String line;

                                while ((line = reader.readLine()) != null) {
                                    response.append(line);
                                }
                            }

                            // Process a successful cart response.
                            if (responseCode >= 200 && responseCode < 300) {

                                JSONObject cartData =
                                        new JSONObject(response.toString());

                                // Return the cart data on the Android main thread.
                                new Handler(Looper.getMainLooper()).post(() ->
                                        callback.onSuccess(cartData)
                                );

                            } else {

                                Log.e(
                                        "CART_API",
                                        "Cart request failed: HTTP " + responseCode
                                );

                                new Handler(Looper.getMainLooper()).post(() ->
                                        callback.onFailure(
                                                "Unable to retrieve cart. HTTP "
                                                        + responseCode
                                        )
                                );
                            }

                        } catch (Exception e) {

                            Log.e("CART_API", "Cart request error", e);

                            String error = e.getMessage();

                            new Handler(Looper.getMainLooper()).post(() ->
                                    callback.onFailure(
                                            error != null
                                                    ? error
                                                    : "Cart connection failed"
                                    )
                            );

                        } finally {

                            // Release the HTTP connection.
                            if (connection != null) {
                                connection.disconnect();
                            }
                        }

                    }).start();

                })
                .addOnFailureListener(e ->
                        callback.onFailure(
                                "Firebase authentication failed: " + e.getMessage()
                        )
                );
    }
}
