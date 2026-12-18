package com.adsama.location

import android.location.Location
import com.adsama.domain.model.Result
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationToken
import com.google.android.gms.tasks.OnFailureListener
import com.google.android.gms.tasks.OnSuccessListener
import com.google.android.gms.tasks.Task
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LocationRepositoryImplTest {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var repository: LocationRepositoryImpl

    @Before
    fun setUp() {
        fusedLocationClient = mockk()
        repository = LocationRepositoryImpl(fusedLocationClient)
    }

    @Test
    fun `getCurrentLocation returns success when location is found`() = runTest {
        val mockLocation = mockk<Location> {
            every { latitude } returns 51.5074
            every { longitude } returns -0.1278
        }
        val mockTask = mockk<Task<Location>>()

        every {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, any<CancellationToken>())
        } returns mockTask

        every { mockTask.addOnSuccessListener(any<OnSuccessListener<Location>>()) } answers {
            val listener = it.invocation.args[0] as OnSuccessListener<Location>
            listener.onSuccess(mockLocation)
            mockTask
        }
        every { mockTask.addOnFailureListener(any()) } returns mockTask

        val result = repository.getCurrentLocation()

        assertTrue(result is Result.Success)
        assertEquals(51.5074, (result as Result.Success).data.latitude, 0.0001)
        assertEquals(-0.1278, result.data.longitude, 0.0001)
    }

    @Test
    fun `getCurrentLocation returns error when location is null`() = runTest {
        val mockTask = mockk<Task<Location>>()

        every {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, any<CancellationToken>())
        } returns mockTask

        every { mockTask.addOnSuccessListener(any<OnSuccessListener<Location>>()) } answers {
            val listener = it.invocation.args[0] as OnSuccessListener<*>
            listener.onSuccess(null)
            mockTask
        }
        every { mockTask.addOnFailureListener(any()) } returns mockTask

        val result = repository.getCurrentLocation()

        assertTrue(result is Result.Error)
        assertEquals("Unable to get current location", (result as Result.Error).error.message)
    }

    @Test
    fun `getCurrentLocation returns error when task fails`() = runTest {
        val mockTask = mockk<Task<Location>>()
        val exception = Exception("GPS error")

        every {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, any<CancellationToken>())
        } returns mockTask

        every { mockTask.addOnSuccessListener(any()) } returns mockTask
        every { mockTask.addOnFailureListener(any<OnFailureListener>()) } answers {
            val listener = it.invocation.args[0] as OnFailureListener
            listener.onFailure(exception)
            mockTask
        }

        val result = repository.getCurrentLocation()

        assertTrue(result is Result.Error)
        assertEquals("GPS error", (result as Result.Error).error.message)
    }

    @Test
    fun `cancelling the caller cancels the location request`() = runTest {
        val mockTask = mockk<Task<Location>>()
        val token = slot<CancellationToken>()
        every {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, capture(token))
        } returns mockTask
        // Never completes, like a location fix that takes a long time.
        every { mockTask.addOnSuccessListener(any()) } returns mockTask
        every { mockTask.addOnFailureListener(any()) } returns mockTask

        val job = launch { repository.getCurrentLocation() }
        runCurrent()
        assertFalse(token.captured.isCancellationRequested)

        job.cancel()
        runCurrent()

        assertTrue(token.captured.isCancellationRequested)
    }
}
