package com.um.greenverse;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.um.greenverse.module0_auth.ProfileFragment;
import com.um.greenverse.module1_explore.ExploreFragment;
import com.um.greenverse.module2_ecowatch.EcoWatchFragment;
import com.um.greenverse.module3_ecoconnect.EcoConnectFragment;
import com.um.greenverse.module4_ecorank.EcoRankFragment;
import com.um.greenverse.core.SessionManager;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BottomNavigationView bottomNavigationView = findViewById(R.id.bottom_navigation);

        if(savedInstanceState == null) {
            loadFragment(new SessionManager(this).isLoggedIn()
                    ? new ExploreFragment() : new ProfileFragment());
        }

        bottomNavigationView.setOnItemSelectedListener(item -> {
            Fragment selectedFragment = null;
            int id = item.getItemId();

            if(id == R.id.nav_explore) {
                selectedFragment = new ExploreFragment();
            } else if (id == R.id.nav_ecowatch) {
                selectedFragment = new EcoWatchFragment();
            } else if (id == R.id.nav_ecoconnect) {
                selectedFragment = new EcoConnectFragment();
            } else if (id == R.id.nav_ecorank) {
                selectedFragment = new EcoRankFragment();
            } else if (id == R.id.nav_profile) {
                selectedFragment = new ProfileFragment();
            }

            if(selectedFragment != null) {
                loadFragment(selectedFragment);
                return true;
            }
            return false;
        });
    }

    private void loadFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }
}
