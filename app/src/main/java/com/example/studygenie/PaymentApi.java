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

public class PaymentApi {

    public interface PaymentIntentCallback{
        void onSuccess(String clientSecret);
        void onFailure(String errorMessage);
    }

    public static void createPaymentIntent(PaymentIntentCallback callback){

        new Thread(() -> {
            HttpURLConnection connection = null;

            try {
                URL url = new URL(
                        BackendConfig.BASE_URL + "/create-payment-intent"
                );

                //temp
                android.util.Log.d(
                        "PAYMENT_API",
                        "Sending request to: " + url
                );

                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Content-Type", "application/json");

                connection.setDoOutput(true);
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);

                try(OutputStream outputStream = connection.getOutputStream()){
                    outputStream.write("{}".getBytes("UTF-8"));

                }

                int responseCode = connection.getResponseCode();

                //temp
                android.util.Log.d(
                        "PAYMENT_API",
                        "Backend response code: " + responseCode
                );

                InputStream inputStream = responseCode >= 200 && responseCode < 300 ?
                        connection.getInputStream() : connection.getErrorStream();

                StringBuilder response = new StringBuilder();

                try(BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))){

                    String line;

                    while((line = reader.readLine()) != null){
                        response.append(line);
                    }
                }

                if(responseCode >= 200 && responseCode < 300){

                    JSONObject json =
                            new JSONObject(response.toString());


                    String clientSecret = json.getString("clientSecret");

                    new Handler(Looper.getMainLooper()).post(() -> callback.onSuccess(clientSecret));
                }else {

                    //temp for test
                    android.util.Log.e(
                            "PAYMENT_API",
                            "HTTP status: " + responseCode
                                    + ", response body: " + response
                    );
                    new Handler(Looper.getMainLooper()).post(() -> callback.onFailure("Backend error: HTTP "+response));

                }

            } catch (Exception e ) {

                //temp
                android.util.Log.e(
                        "PAYMENT_API",
                        "Payment request failed",
                        e
                );

                String errorMessage = e.getMessage();
                new Handler(Looper.getMainLooper()).post(() ->
                        callback.onFailure(
                                errorMessage != null
                                        ? errorMessage
                                        : "Payment connection failed"
                        )
                );

            } finally {
                if(connection != null){
                    connection.disconnect();
                }
            }
        }).start();

    }
}
