package com.example.afyanguqueue

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Profile(
    val id: String = "",
    val name: String = "",
    val role: String = "patient",   // "patient" or "staff"
    val email: String = "",
    val phone: String = ""
)

@Serializable
data class Doctor(
    val id: String = "",
    val name: String = "",
    val specialty: String = "",
    @SerialName("available_slots") val availableSlots: List<String> = emptyList(),
    @SerialName("photo_url") val photoUrl: String? = null
)

// Used only when inserting: the database creates the id itself
@Serializable
data class NewDoctor(
    val name: String,
    val specialty: String,
    @SerialName("available_slots") val availableSlots: List<String>
)

@Serializable
data class Appointment(
    val id: String = "",
    @SerialName("patient_id") val patientId: String = "",
    @SerialName("patient_name") val patientName: String = "",
    @SerialName("doctor_id") val doctorId: String = "",
    @SerialName("doctor_name") val doctorName: String = "",
    val date: String = "",                                  // "2026-12-05"
    @SerialName("time_slot") val timeSlot: String = "",     // "09:30"
    @SerialName("queue_number") val queueNumber: Int = 0,
    val status: String = "upcoming",                        // upcoming / completed / cancelled
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class QueueStatus(
    @SerialName("doctor_id") val doctorId: String = "",
    val date: String = "",
    @SerialName("last_issued_number") val lastIssuedNumber: Int = 0,
    @SerialName("now_serving") val nowServing: Int = 0
)