package com.example.data

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

data class AutocompletePrediction(
    val description: String,
    val placeId: String
)

data class PlaceDetailsResult(
    val address: String,
    val latitude: Double,
    val longitude: Double
)

object PlacesService {
    private val client = OkHttpClient()

    // Fallback static dataset for local searching when API key is not configured or fails
    private val fallbackLocations = listOf(
        PlaceDetailsResult("124 Main Street, Downtown Sector", 37.7749, -122.4194),
        PlaceDetailsResult("850 Mission Street, San Francisco, CA", 37.7828, -122.4063),
        PlaceDetailsResult("Golden Gate Park, San Francisco, CA", 37.7694, -122.4862),
        PlaceDetailsResult("Union Square, San Francisco, CA", 37.7879, -122.4074),
        PlaceDetailsResult("Fisherman's Wharf, San Francisco, CA", 37.8080, -122.4177),
        PlaceDetailsResult("Civic Center Plaza, San Francisco, CA", 37.7794, -122.4170),
        PlaceDetailsResult("Lombard Street, San Francisco, CA", 37.8021, -122.4187),
        PlaceDetailsResult("Coit Tower, Telegraph Hill, San Francisco, CA", 37.8024, -122.4058),
        PlaceDetailsResult("Sutro Baths, Point Lobos Avenue, San Francisco, CA", 37.7796, -122.5137),
        PlaceDetailsResult("Palace of Fine Arts, Baker Street, San Francisco, CA", 37.8029, -122.4484),
        PlaceDetailsResult("Dolores Park, 19th Street, San Francisco, CA", 37.7596, -122.4269),
        PlaceDetailsResult("Ferry Building, The Embarcadero, San Francisco, CA", 37.7955, -122.3937),
        PlaceDetailsResult("Salesforce Tower, Mission Street, San Francisco, CA", 37.7897, -122.3972),
        PlaceDetailsResult("Chinatown Gateway, Bush Street, San Francisco, CA", 37.7907, -122.4056),
        PlaceDetailsResult("Ghirardelli Square, Beach Street, San Francisco, CA", 37.8059, -122.4225)
    )

    private fun getApiKey(): String {
        return try {
            BuildConfig.MAPS_API_KEY
        } catch (e: Exception) {
            ""
        }
    }

    private fun isApiKeyValid(key: String): Boolean {
        return key.isNotEmpty() && 
               key != "YOUR_MAPS_API_KEY" && 
               key != "default_maps_api_key" && 
               !key.startsWith("YOUR_")
    }

    /**
     * Fetch autocomplete predictions for a given query string
     */
    suspend fun getAutocompleteSuggestions(query: String): List<AutocompletePrediction> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()

        val apiKey = getApiKey()
        if (!isApiKeyValid(apiKey)) {
            Log.d("PlacesService", "Using local fallback prediction matching for query: '$query'")
            return@withContext fallbackLocations.filter { 
                it.address.contains(query, ignoreCase = true) 
            }.map { 
                AutocompletePrediction(it.address, "local_id_${it.address.hashCode()}") 
            }
        }

        try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val url = "https://maps.googleapis.com/maps/api/place/autocomplete/json?input=$encodedQuery&types=geocode|address&key=$apiKey"
            
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw Exception("Unsuccessful API request: ${response.code}")
                }
                val bodyString = response.body?.string() ?: return@withContext emptyList()
                val json = JSONObject(bodyString)
                val status = json.optString("status")
                
                if (status != "OK" && status != "ZERO_RESULTS") {
                    Log.e("PlacesService", "Google Places API error status: $status")
                    // Fall back to local search if Google API complains (e.g. key restriction issue)
                    return@withContext fallbackLocations.filter { 
                        it.address.contains(query, ignoreCase = true) 
                    }.map { 
                        AutocompletePrediction(it.address, "local_id_${it.address.hashCode()}") 
                    }
                }

                val predictionsArray = json.getJSONArray("predictions")
                val results = mutableListOf<AutocompletePrediction>()
                for (i in 0 until predictionsArray.length()) {
                    val pred = predictionsArray.getJSONObject(i)
                    results.add(
                        AutocompletePrediction(
                            description = pred.getString("description"),
                            placeId = pred.getString("place_id")
                        )
                    )
                }
                return@withContext results
            }
        } catch (e: Exception) {
            Log.e("PlacesService", "Error during Google Places API fetch", e)
            // Robust fallback on exception
            return@withContext fallbackLocations.filter { 
                it.address.contains(query, ignoreCase = true) 
            }.map { 
                AutocompletePrediction(it.address, "local_id_${it.address.hashCode()}") 
            }
        }
    }

    /**
     * Fetch place details (formatted address and coordinates) for a selected prediction
     */
    suspend fun getPlaceDetails(placeId: String, description: String = ""): PlaceDetailsResult? = withContext(Dispatchers.IO) {
        if (placeId.startsWith("local_id_")) {
            // Find in local fallbacks
            return@withContext fallbackLocations.firstOrNull { 
                "local_id_${it.address.hashCode()}" == placeId || it.address == description
            }
        }

        val apiKey = getApiKey()
        if (!isApiKeyValid(apiKey)) {
            return@withContext fallbackLocations.firstOrNull { 
                it.address == description 
            }
        }

        try {
            val url = "https://maps.googleapis.com/maps/api/place/details/json?place_id=$placeId&fields=geometry,formatted_address&key=$apiKey"
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bodyString = response.body?.string() ?: return@withContext null
                val json = JSONObject(bodyString)
                val status = json.optString("status")
                
                if (status != "OK") {
                    Log.e("PlacesService", "Google Place Details error status: $status")
                    return@withContext null
                }

                val result = json.getJSONObject("result")
                val formattedAddress = result.optString("formatted_address", description)
                val geometry = result.getJSONObject("geometry")
                val location = geometry.getJSONObject("location")
                val lat = location.getDouble("lat")
                val lng = location.getDouble("lng")

                return@withContext PlaceDetailsResult(
                    address = formattedAddress,
                    latitude = lat,
                    longitude = lng
                )
            }
        } catch (e: Exception) {
            Log.e("PlacesService", "Error calling Place Details API", e)
            return@withContext fallbackLocations.firstOrNull { it.address == description }
        }
    }
}
