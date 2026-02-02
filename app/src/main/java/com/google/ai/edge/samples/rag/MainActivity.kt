package com.google.ai.edge.samples.rag

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupActionBarWithNavController
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_navigation)
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)

        // Setup BottomNavigation
        bottomNav.setupWithNavController(navController)

        // Setup Toolbar
        // Keep Home and Chat as top level destinations (no back button)
        val appBarConfiguration = AppBarConfiguration(
            setOf(R.id.catalogueFragment, R.id.chatFragment)
        )
        // We are using a custom Toolbar, so we use its method or setupActionBarWithNavController if we set it as support action bar
        // But since we use MaterialToolbar directly:
        toolbar.setupWithNavController(navController, appBarConfiguration)
        
        // Handle Toolbar Menu Clicks
        toolbar.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                R.id.action_downloads -> {
                    navController.navigate(R.id.downloadFragment)
                    true
                }
                else -> false
            }
        }

        // Hide BottomNav on non-top-level fragments (like Download)
        navController.addOnDestinationChangedListener { _, destination, _ ->
            if (destination.id == R.id.downloadFragment) {
                bottomNav.visibility = View.GONE
                toolbar.visibility = View.VISIBLE
            } else {
                bottomNav.visibility = View.VISIBLE
                toolbar.visibility = View.VISIBLE
            }
        }
    }


}
