package com.example.studygenie;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.NumberFormat;
import java.util.Currency;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * US-17 (External API 1): converts CAD prices with the Frankfurter currency API.
 * - Rates are downloaded off the main thread.
 * - The chosen currency (CAD, USD, EUR, INR) is remembered on the phone.
 * - If the rates can't be loaded (offline), prices fall back to CAD.
 */
public final class CurrencyHelper {

    public static final String[] CURRENCIES = {"CAD", "USD", "EUR", "INR"};

    private static final String API_URL =
            "https://api.frankfurter.dev/v1/latest?base=CAD&symbols=USD,EUR,INR";

    private static final String PREFS = "currency_prefs";
    private static final String KEY_SELECTED = "selected_currency";

    // Rates from 1 CAD to each currency, e.g. USD -> 0.73
    private static final Map<String, Double> rates = new HashMap<>();

    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface OnRatesLoaded {
        void onDone(boolean success);
    }

    private CurrencyHelper() {
    }

    public static String getSelected(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return prefs.getString(KEY_SELECTED, "CAD");
    }

    private static void setSelected(Context context, String code) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SELECTED, code)
                .apply();
    }

    public static boolean hasRates() {
        synchronized (rates) {
            return !rates.isEmpty();
        }
    }

    /** Downloads today's rates in the background, then calls back on the main thread. */
    public static void loadRates(OnRatesLoaded callback) {
        executor.execute(() -> {
            boolean success = false;
            HttpURLConnection connection = null;
            try {
                URL url = new URL(API_URL);
                connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);

                if (connection.getResponseCode() == HttpURLConnection.HTTP_OK) {
                    StringBuilder body = new StringBuilder();
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(connection.getInputStream()))) {
                        String line;
                        while ((line = reader.readLine()) != null) {
                            body.append(line);
                        }
                    }

                    // {"amount":1.0,"base":"CAD","date":"...","rates":{"EUR":0.62,"INR":61.2,"USD":0.73}}
                    JSONObject json = new JSONObject(body.toString());
                    JSONObject ratesJson = json.getJSONObject("rates");

                    synchronized (rates) {
                        rates.clear();
                        Iterator<String> keys = ratesJson.keys();
                        while (keys.hasNext()) {
                            String code = keys.next();
                            rates.put(code, ratesJson.getDouble(code));
                        }
                    }
                    success = true;
                }
            } catch (Exception e) {
                success = false; // offline or bad response: prices stay in CAD
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }

            boolean result = success;
            if (callback != null) {
                mainHandler.post(() -> callback.onDone(result));
            }
        });
    }

    /** Formats a CAD price in the chosen currency, or in CAD if rates aren't available. */
    public static String format(Context context, double priceCad) {
        NumberFormat cadFormat = NumberFormat.getCurrencyInstance(Locale.CANADA);
        String code = getSelected(context);

        if ("CAD".equals(code)) {
            return cadFormat.format(priceCad);
        }

        Double rate;
        synchronized (rates) {
            rate = rates.get(code);
        }
        if (rate == null) {
            return cadFormat.format(priceCad); // fallback to CAD
        }

        NumberFormat format = NumberFormat.getCurrencyInstance(Locale.CANADA);
        format.setCurrency(Currency.getInstance(code));
        return format.format(priceCad * rate);
    }

    /** Always formats in CAD (the currency Stripe charges in). */
    public static String formatCad(double priceCad) {
        return NumberFormat.getCurrencyInstance(Locale.CANADA).format(priceCad);
    }

    /** Shows the CAD / USD / EUR / INR picker. onChanged runs after a new choice is ready. */
    public static void showPicker(Context context, Runnable onChanged) {
        String current = getSelected(context);
        int checked = 0;
        for (int i = 0; i < CURRENCIES.length; i++) {
            if (CURRENCIES[i].equals(current)) {
                checked = i;
            }
        }

        new AlertDialog.Builder(context)
                .setTitle("Show prices in")
                .setSingleChoiceItems(CURRENCIES, checked, (dialog, which) -> {
                    String code = CURRENCIES[which];
                    setSelected(context, code);
                    dialog.dismiss();

                    if ("CAD".equals(code) || hasRates()) {
                        onChanged.run();
                    } else {
                        loadRates(success -> {
                            if (!success) {
                                Toast.makeText(context,
                                        "Can't load exchange rates. Showing CAD.",
                                        Toast.LENGTH_LONG).show();
                            }
                            onChanged.run();
                        });
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}