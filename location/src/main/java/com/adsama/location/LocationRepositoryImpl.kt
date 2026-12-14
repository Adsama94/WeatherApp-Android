package com.adsama.location

import android.annotation.SuppressLint
import com.adsama.domain.LocationRepository
import com.adsama.domain.model.DomainError
import com.adsama.domain.model.Result
import com.adsama.domain.model.WeatherLocation
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import kotlin.coroutines.resume

class LocationRepositoryImpl @Inject constructor(
    private val fusedLocationClient: FusedLocationProviderClient
) : LocationRepository {

    @SuppressLint("MissingPermission")
    override suspend fun getCurrentLocation(): Result<WeatherLocation> =
        suspendCancellableCoroutine { continuation ->
            // Stop the location request if the caller goes away (e.g. the screen is closed).
            val cancellationSource = CancellationTokenSource()
            continuation.invokeOnCancellation { cancellationSource.cancel() }

            // The app only holds ACCESS_COARSE_LOCATION, which can't deliver high accuracy;
            // city-level weather only needs balanced (~100m) accuracy anyway.
            fusedLocationClient.getCurrentLocation(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                cancellationSource.token
            )
                .addOnSuccessListener { location ->
                    if (location != null) {
                        continuation.resume(
                            Result.Success(
                                WeatherLocation(
                                    name = "Current Location",
                                    region = "",
                                    country = "",
                                    latitude = location.latitude,
                                    longitude = location.longitude
                                )
                            )
                        )
                    } else {
                        continuation.resume(Result.Error(DomainError.UnknownError("Unable to get current location")))
                    }
                }
                .addOnFailureListener { e ->
                    continuation.resume(
                        Result.Error(
                            DomainError.UnknownError(
                                e.message ?: "Location error"
                            )
                        )
                    )
                }
        }
}
