package com.example.studygenie;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.fragment.app.Fragment;

public class CartFragment extends Fragment {
    public CartFragment() {
        // Required empty public constructor
    }
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_cart, container, false);

        Button btnCheckout = view.findViewById(R.id.btnCheckout);

        btnCheckout.setOnClickListener(v ->
            {
                // Start the Checkout activity
                Intent intent = new Intent(requireContext(), Checkout.class);
                startActivity(intent);

        });
        return view;
    }

}
