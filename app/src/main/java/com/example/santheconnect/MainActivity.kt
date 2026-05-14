package com.example.santheconnect

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.ai.client.generativeai.GenerativeModel
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import org.maplibre.android.WellKnownTileServer
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var mapView: MapView
    private var mapLibreMap: MapLibreMap? = null
    private val db = FirebaseFirestore.getInstance()
    private val locationMap = mutableMapOf<String, SantheLocation>()

    private val allLocations = listOf(
        SantheLocation("Kulashekara Santhe", "santhe", 12.883804, 74.873763, "Weekly Saturday market", "Saturday"),
        SantheLocation("Shri Krishna Bhelpuri House", "food", 12.866313, 74.838374, "Famous local bhelpuri", ""),
        SantheLocation("Machali", "food", 12.875762, 74.840326, "Fresh seafood restaurant", ""),
        SantheLocation("Thimmappa Seafood Restaurant", "food", 12.885246, 74.840381, "Authentic coastal seafood", ""),
        SantheLocation("Kesari Restaurant", "food", 12.872014, 74.852440, "Local favourite restaurant", ""),
        SantheLocation("Yadav's Charmuri", "food", 12.856868, 74.838886, "Popular street charmuri", ""),
        SantheLocation("Maharaja Restaurant", "food", 12.873861, 74.848589, "Classic Mangalorean meals", ""),
        SantheLocation("Sri Durga Darshini", "food", 12.879022, 74.853324, "Authentic vegetarian darshini", ""),
        SantheLocation("Pabbas Ideal Ice Cream", "food", 12.886455, 74.838365, "Iconic Mangaluru ice cream", ""),
        SantheLocation("Naturals Just Sundar", "food", 12.885953, 74.832855, "Natural fruit ice creams", ""),
        SantheLocation("Apsara Ice Cream", "food", 12.881351, 74.861837, "Beloved local ice cream spot", "")
    )

    private val geminiModel = GenerativeModel(
        modelName = "gemini-1.5-flash",
        apiKey = "AIzaSyBnCER_nKjiZzE9yR_ktWNogZ0Oq8lVp_s"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this, "", WellKnownTileServer.MapLibre)
        setContentView(R.layout.activity_main)

        mapView = findViewById(R.id.mapView)
        mapView.onCreate(savedInstanceState)

        forceReseedFirestore()

        mapView.getMapAsync { map ->
            mapLibreMap = map
            map.setStyle("https://tiles.openfreemap.org/styles/liberty") {
                map.cameraPosition = CameraPosition.Builder()
                    .target(LatLng(12.875, 74.845))
                    .zoom(12.5)
                    .build()

                map.setOnMarkerClickListener { marker ->
                    val loc = locationMap[marker.title]
                    showLocationSheet(
                        name = marker.title ?: "",
                        description = marker.snippet ?: "",
                        category = loc?.category ?: "",
                        santheDay = loc?.santheDay ?: "",
                        lat = loc?.lat ?: 0.0,
                        lng = loc?.lng ?: 0.0
                    )
                    true
                }

                showWelcomeSheet()
            }
        }

        findViewById<ExtendedFloatingActionButton>(R.id.fabMenu).setOnClickListener {
            showWelcomeSheet()
        }
    }

    private fun showWelcomeSheet() {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_welcome, null)

        view.findViewById<View>(R.id.btnCuisine).setOnClickListener {
            dialog.dismiss()
            loadMarkers("food")
            findViewById<ExtendedFloatingActionButton>(R.id.fabMenu).text = "🍽 Cuisines"
        }

        view.findViewById<View>(R.id.btnSanthe).setOnClickListener {
            dialog.dismiss()
            loadMarkers("santhe")
            findViewById<ExtendedFloatingActionButton>(R.id.fabMenu).text = "🛒 Santhe"
        }

        dialog.setContentView(view)
        dialog.setCancelable(true)
        dialog.show()
    }

    private fun loadMarkers(category: String) {
        val map = mapLibreMap ?: return
        map.clear()
        locationMap.clear()

        val today = Calendar.getInstance()
            .getDisplayName(Calendar.DAY_OF_WEEK, Calendar.LONG, Locale.ENGLISH) ?: ""

        val filtered = allLocations.filter { it.category == category }

        if (category == "santhe") {
            val todaySanthes = filtered.filter {
                it.santheDay.equals(today, ignoreCase = true)
            }
            if (todaySanthes.isEmpty()) {
                showNoSantheSheet(today)
                return
            }
            todaySanthes.forEach { addMarker(map, it) }
        } else {
            filtered.forEach { addMarker(map, it) }
        }
    }

    private fun addMarker(map: MapLibreMap, loc: SantheLocation) {
        val marker = map.addMarker(
            MarkerOptions()
                .position(LatLng(loc.lat, loc.lng))
                .title(loc.name)
                .snippet(loc.description)
        )
        marker?.let { locationMap[it.title] = loc }
    }

    private fun showNoSantheSheet(today: String) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_no_santhe, null)
        view.findViewById<TextView>(R.id.tvMessage).text =
            "No santhe today ($today).\nCome back on Saturday for the Kulashekara Santhe!"
        view.findViewById<View>(R.id.btnBack).setOnClickListener {
            dialog.dismiss()
            showWelcomeSheet()
        }
        dialog.setContentView(view)
        dialog.show()
    }

    private fun showLocationSheet(
        name: String,
        description: String,
        category: String,
        santheDay: String,
        lat: Double,
        lng: Double
    ) {
        val dialog = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_location, null)

        val emoji = when {
            category == "santhe" -> "🛒"
            name.contains("ice cream", ignoreCase = true) ||
                    name.contains("naturals", ignoreCase = true) ||
                    name.contains("apsara", ignoreCase = true) -> "🍦"
            name.contains("seafood", ignoreCase = true) ||
                    name.contains("machali", ignoreCase = true) -> "🦞"
            name.contains("bhelpuri", ignoreCase = true) ||
                    name.contains("charmuri", ignoreCase = true) -> "🥗"
            else -> "🍽"
        }

        view.findViewById<TextView>(R.id.tvEmoji).text = emoji
        view.findViewById<TextView>(R.id.tvName).text = name
        view.findViewById<TextView>(R.id.tvCategory).text =
            "⭐ Local Favorite  |  ${category.replaceFirstChar { it.uppercase() }}"

        val tvSantheDay = view.findViewById<TextView>(R.id.tvSantheDay)
        if (santheDay.isNotEmpty()) {
            tvSantheDay.visibility = View.VISIBLE
            tvSantheDay.text = "🗓 Santhe day: $santheDay"
        } else {
            tvSantheDay.visibility = View.GONE
        }

        val tvAiDesc = view.findViewById<TextView>(R.id.tvAiDescription)
        tvAiDesc.text = "Loading info..."

        MainScope().launch {
            try {
                val prompt = "In 2-3 short sentences, describe '$name' in Mangaluru, India. Mention what it's known for and why locals love it. Keep it warm and friendly."
                val response = geminiModel.generateContent(prompt)
                tvAiDesc.text = response.text ?: description
            } catch (e: Exception) {
                tvAiDesc.text = description
            }
        }

        view.findViewById<Button>(R.id.btnDirections).setOnClickListener {
            val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($name)")
            startActivity(Intent(Intent.ACTION_VIEW, uri))
            dialog.dismiss()
        }

        view.findViewById<Button>(R.id.btnViewMore).setOnClickListener {
            val uri = Uri.parse("https://www.google.com/search?q=$name Mangaluru")
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }

        dialog.setContentView(view)
        dialog.show()
    }

    private fun forceReseedFirestore() {
        db.collection("locations").get().addOnSuccessListener { result ->
            for (doc in result) doc.reference.delete()
            allLocations.forEach { loc ->
                db.collection("locations").add(
                    hashMapOf(
                        "name" to loc.name,
                        "category" to loc.category,
                        "lat" to loc.lat,
                        "lng" to loc.lng,
                        "description" to loc.description,
                        "santhe_day" to loc.santheDay
                    )
                )
            }
        }
    }

    override fun onStart() { super.onStart(); mapView.onStart() }
    override fun onResume() { super.onResume(); mapView.onResume() }
    override fun onPause() { super.onPause(); mapView.onPause() }
    override fun onStop() { super.onStop(); mapView.onStop() }
    override fun onDestroy() { super.onDestroy(); mapView.onDestroy() }
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mapView.onSaveInstanceState(outState)
    }
    override fun onLowMemory() { super.onLowMemory(); mapView.onLowMemory() }
}