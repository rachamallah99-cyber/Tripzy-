package com.example.firebase

import android.content.Context
import com.example.R
import com.example.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class YatraRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- USER PROFILE & PASSPORT STATE ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val cleanName = displayName.ifBlank { "Traveler" }.take(80)
                val cleanEmail = email.take(120)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", cleanName)
                    if (cleanEmail.isNotBlank()) put("email", cleanEmail)
                    put("visitedStates", emptyList<String>())
                    put("wishlistStates", listOf("TN"))
                    put("wishlistPlaceIds", emptyList<String>())
                    put("preferredLanguage", "EN")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePassportSets(
        visitedStates: List<String>? = null,
        wishlistStates: List<String>? = null,
        wishlistPlaceIds: List<String>? = null,
        preferredLanguage: String? = null
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (visitedStates != null) updates["visitedStates"] = visitedStates.distinct().take(36)
            if (wishlistStates != null) updates["wishlistStates"] = wishlistStates.distinct().take(36)
            if (wishlistPlaceIds != null) updates["wishlistPlaceIds"] = wishlistPlaceIds.distinct().take(100)
            if (preferredLanguage != null && preferredLanguage in listOf("EN", "HI", "TE")) {
                updates["preferredLanguage"] = preferredLanguage
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PASSPORT ENTRIES ---

    fun observePassportEntries(userId: String): Flow<List<PassportEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val colRef = db.collection("users").document(uid).collection("passport_entries")
        emitAll(
            colRef.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PassportEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, colRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun addPassportEntry(
        placeId: String,
        placeName: String,
        stateCode: String,
        visitDate: String,
        note: String,
        photoLabel: String
    ): Result<Unit> {
        var path = "users/passport_entries"
        return try {
            val uid = requireUserId()
            val entryId = "pe_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val docRef = db.collection("users").document(uid).collection("passport_entries").document(entryId)
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "placeId" to placeId.take(80).ifBlank { "custom" },
                "placeName" to placeName.trim().take(120).ifBlank { "Visited Place" },
                "stateCode" to stateCode.uppercase().take(5).ifBlank { "TN" },
                "visitDate" to visitDate.take(30).ifBlank { "2026-12-12" },
                "note" to note.trim().take(500),
                "photoLabel" to photoLabel.trim().take(120),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePassportEntry(entryId: String): Result<Unit> {
        var path = "users/passport_entries/$entryId"
        return try {
            val uid = requireUserId()
            val cleanId = entryId.trim()
            require(cleanId.isNotBlank()) { "Invalid passport entry ID" }
            val docRef = db.collection("users").document(uid)
                .collection("passport_entries").document(cleanId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TRIPS & COLLABORATION ---

    fun observeMyTrips(userId: String): Flow<List<TripPlan>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val query = db.collection("trips").whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TripPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "trips")
                    }
                    throw error
                }
        )
    }

    suspend fun saveTripPlan(
        input: TripDraftInput,
        blocks: List<ItineraryBlock>,
        ownerName: String,
        status: String = "upcoming"
    ): Result<String> {
        var path = "trips"
        return try {
            val uid = requireUserId()
            val tripId = "trip_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val inviteCode = "YTR${UUID.randomUUID().toString().replace("-", "").take(5).uppercase()}"
            val docRef = db.collection("trips").document(tripId)
            path = docRef.path

            val blockMaps = blocks.take(60).map { b ->
                mapOf(
                    "id" to b.id,
                    "day" to b.day,
                    "orderInDay" to b.orderInDay,
                    "durationMins" to b.durationMins,
                    "title" to b.title,
                    "openCloseHours" to b.openCloseHours,
                    "bestTimeToVisit" to b.bestTimeToVisit,
                    "howToVisit" to b.howToVisit,
                    "subtitle" to b.subtitle,
                    "blockType" to b.blockType,
                    "placeId" to b.placeId,
                    "costInr" to b.costInr
                )
            }

            val tripTitle = "${input.fromCity} to ${input.toCity} (${input.days}D)".take(120)
            val tripPayload = mapOf(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "memberNames" to listOf(ownerName.ifBlank { "Traveler" }.take(60)),
                "inviteCode" to inviteCode,
                "title" to tripTitle,
                "fromCity" to input.fromCity.take(80).ifBlank { "Chennai" },
                "toCity" to input.toCity.take(80).ifBlank { "Madurai" },
                "toStateCode" to input.toStateCode.take(5).ifBlank { "TN" },
                "startDate" to input.startDate.take(30).ifBlank { "2026-12-20" },
                "days" to input.days.coerceIn(1, 30),
                "adults" to input.adults.coerceIn(1, 20),
                "kids" to input.kids.coerceIn(0, 20),
                "seniors" to input.seniors.coerceIn(0, 20),
                "budgetInr" to input.budgetInr.coerceIn(0, 5000000),
                "travelMode" to input.travelMode.label.take(40),
                "routePreference" to input.routePreference.label.take(40),
                "status" to status,
                "interests" to input.interests.map { it.label }.take(15),
                "itineraryBlocks" to blockMaps,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(tripPayload).await()

            val inviteRef = db.collection("trip_invites").document(inviteCode)
            inviteRef.set(
                mapOf(
                    "inviteCode" to inviteCode,
                    "tripId" to tripId,
                    "ownerId" to uid,
                    "tripTitle" to tripTitle,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(inviteCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTripStatus(tripId: String, newStatus: String): Result<Unit> {
        var path = "trips/$tripId"
        return try {
            requireUserId()
            require(newStatus in listOf("wishlist", "upcoming", "completed"))
            val docRef = db.collection("trips").document(tripId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinTripByInviteCode(rawCode: String, memberName: String): Result<String> {
        var path = "trip_invites"
        return try {
            val uid = requireUserId()
            val code = rawCode.trim().uppercase()
            require(code.length in 4..16 && code.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Invalid invite code format"
            }
            val inviteSnap = db.collection("trip_invites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Invite code '$code' not found."))
            }
            val tripId = inviteSnap.getString("tripId")
                ?: return Result.failure(IllegalStateException("Invite missing trip ID."))
            val tripTitle = inviteSnap.getString("tripTitle") ?: "Group Trip"

            val tripRef = db.collection("trips").document(tripId)
            path = tripRef.path
            val tripSnap = tripRef.get().await()
            val existingMembers = (tripSnap.get("memberUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?: emptyList()
            val existingNames = (tripSnap.get("memberNames") as? List<*>)
                ?.filterIsInstance<String>()
                ?: emptyList()

            if (uid !in existingMembers) {
                tripRef.update(
                    mapOf(
                        "memberUids" to (existingMembers + uid).take(20),
                        "memberNames" to (existingNames + memberName.ifBlank { "Friend" }.take(60)).take(20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(tripTitle)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- GROUP VOTING ---

    fun observePlaceVotes(tripId: String, userId: String): Flow<List<PlaceVote>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val query = db.collection("trips").document(tripId)
            .collection("place_votes")
            .whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { it.toObjects(PlaceVote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "trips/$tripId/place_votes")
                    }
                    throw error
                }
        )
    }

    suspend fun togglePlaceVote(
        trip: TripPlan,
        placeId: String,
        placeName: String,
        upvote: Boolean
    ): Result<Unit> {
        var path = "trips/${trip.id}/place_votes/$placeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("trips").document(trip.id)
                .collection("place_votes").document(placeId)
            path = docRef.path
            val snap = docRef.get().await()
            val members = trip.memberUids.distinct().take(20)

            if (!snap.exists()) {
                val up = if (upvote) listOf(uid) else emptyList()
                val down = if (!upvote) listOf(uid) else emptyList()
                docRef.set(
                    mapOf(
                        "tripId" to trip.id,
                        "placeId" to placeId,
                        "placeName" to placeName.take(120),
                        "memberUids" to members,
                        "upvoterUids" to up,
                        "downvoterUids" to down,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val currentUp = (snap.get("upvoterUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                val currentDown = (snap.get("downvoterUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                val newUp = if (upvote) {
                    if (uid in currentUp) currentUp - uid else (currentUp + uid).distinct()
                } else currentUp - uid
                val newDown = if (!upvote) {
                    if (uid in currentDown) currentDown - uid else (currentDown + uid).distinct()
                } else currentDown - uid

                docRef.update(
                    mapOf(
                        "memberUids" to members,
                        "upvoterUids" to newUp.take(20),
                        "downvoterUids" to newDown.take(20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- GROUP EXPENSES ---

    fun observeTripExpenses(tripId: String, userId: String): Flow<List<TripExpense>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val query = db.collection("trips").document(tripId)
            .collection("expenses")
            .whereArrayContains("memberUids", uid)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(TripExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "trips/$tripId/expenses")
                    }
                    throw error
                }
        )
    }

    suspend fun addTripExpense(
        trip: TripPlan,
        paidByName: String,
        title: String,
        category: String,
        amountInr: Int
    ): Result<Unit> {
        var path = "trips/${trip.id}/expenses"
        return try {
            val uid = requireUserId()
            val expId = "exp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val docRef = db.collection("trips").document(trip.id).collection("expenses").document(expId)
            path = docRef.path
            val validCat = if (category in listOf("Travel", "Stay", "Food", "Tickets", "Other")) category else "Other"
            docRef.set(
                mapOf(
                    "tripId" to trip.id,
                    "memberUids" to trip.memberUids.distinct().take(20),
                    "paidByUid" to uid,
                    "paidByName" to paidByName.trim().take(60).ifBlank { "Member" },
                    "title" to title.trim().take(100).ifBlank { "Shared Expense" },
                    "category" to validCat,
                    "amountInr" to amountInr.coerceIn(1, 1000000),
                    "splitCount" to trip.memberUids.size.coerceIn(1, 20),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- DATA ERROR REPORTS & ADMIN ---

    fun observeMyErrorReports(userId: String): Flow<List<ErrorReport>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val query = db.collection("error_reports").whereEqualTo("userId", uid)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ErrorReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "error_reports")
                    }
                    throw error
                }
        )
    }

    suspend fun submitErrorReport(
        targetType: String,
        targetId: String,
        targetName: String,
        issueType: String,
        details: String
    ): Result<Unit> {
        var path = "error_reports"
        return try {
            val uid = requireUserId()
            val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val docRef = db.collection("error_reports").document(reportId)
            path = docRef.path
            val safeType = if (targetType in listOf("place", "route", "stay", "other")) targetType else "other"
            val cleanDetails = details.trim().take(500)
            require(cleanDetails.length >= 3) { "Please describe the error (at least 3 characters)." }

            docRef.set(
                mapOf(
                    "userId" to uid,
                    "targetType" to safeType,
                    "targetId" to targetId.take(80).ifBlank { "general" },
                    "targetName" to targetName.trim().take(120).ifBlank { "Catalog Entry" },
                    "issueType" to issueType.trim().take(60).ifBlank { "Wrong Info" },
                    "details" to cleanDetails,
                    "status" to "open",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateErrorReportStatus(reportId: String, newStatus: String): Result<Unit> {
        var path = "error_reports/$reportId"
        return try {
            requireUserId()
            require(newStatus in listOf("open", "reviewed", "resolved"))
            val docRef = db.collection("error_reports").document(reportId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- COMMUNITY UNIDENTIFIED SPOTS ---

    fun observeCommunityPlaces(): Flow<List<CommunityPlace>> = flow {
        val uid = requireUserId()
        val query = db.collection("community_places").whereEqualTo("visibility", "public")
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CommunityPlace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt }
                }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, "community_places")
                    }
                    throw error
                }
        )
    }

    suspend fun addCommunityPlace(
        authorName: String,
        name: String,
        city: String,
        stateCode: String,
        category: String,
        lat: Double,
        lng: Double,
        timings: String,
        bestTimeToVisit: String,
        howToReach: String,
        historySummary: String,
        entryFeeInr: Int,
        safetyTips: String
    ): Result<String> {
        var path = "community_places"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(120)
            require(cleanName.length >= 2) { "Spot name must be at least 2 characters." }
            val cleanCity = city.trim().take(80).ifBlank { "Local Town" }
            val placeId = "cp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val docRef = db.collection("community_places").document(placeId)
            path = docRef.path

            val payload = mapOf(
                "authorUid" to uid,
                "authorName" to authorName.trim().take(80).ifBlank { "Traveler" },
                "visibility" to "public",
                "name" to cleanName,
                "city" to cleanCity,
                "stateCode" to stateCode.trim().uppercase().take(5).ifBlank { "TN" },
                "category" to category.trim().take(40).ifBlank { "Temples" },
                "lat" to lat.coerceIn(5.0, 38.0),
                "lng" to lng.coerceIn(67.0, 98.0),
                "timings" to timings.trim().take(140).ifBlank { "06:00 AM – 06:00 PM" },
                "bestTimeToVisit" to bestTimeToVisit.trim().take(160).ifBlank { "Early morning or late afternoon" },
                "howToReach" to howToReach.trim().take(300).ifBlank { "Reachable via local bus, auto, or cab from $cleanCity." },
                "historySummary" to historySummary.trim().take(600).ifBlank { "User-added local destination in $cleanCity." },
                "entryFeeInr" to entryFeeInr.coerceIn(0, 50000),
                "safetyTips" to safetyTips.trim().take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(placeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCommunityPlace(
        placeId: String,
        name: String,
        city: String,
        stateCode: String,
        category: String,
        lat: Double,
        lng: Double,
        timings: String,
        bestTimeToVisit: String,
        howToReach: String,
        historySummary: String,
        entryFeeInr: Int,
        safetyTips: String
    ): Result<Unit> {
        var path = "community_places/$placeId"
        return try {
            requireUserId()
            val cleanName = name.trim().take(120)
            require(cleanName.length >= 2) { "Spot name must be at least 2 characters." }
            val cleanCity = city.trim().take(80).ifBlank { "Local Town" }
            val docRef = db.collection("community_places").document(placeId)
            path = docRef.path

            val updates = mapOf(
                "name" to cleanName,
                "city" to cleanCity,
                "stateCode" to stateCode.trim().uppercase().take(5).ifBlank { "TN" },
                "category" to category.trim().take(40).ifBlank { "Temples" },
                "lat" to lat.coerceIn(5.0, 38.0),
                "lng" to lng.coerceIn(67.0, 98.0),
                "timings" to timings.trim().take(140).ifBlank { "06:00 AM – 06:00 PM" },
                "bestTimeToVisit" to bestTimeToVisit.trim().take(160).ifBlank { "Early morning or late afternoon" },
                "howToReach" to howToReach.trim().take(300).ifBlank { "Reachable via local bus, auto, or cab from $cleanCity." },
                "historySummary" to historySummary.trim().take(600).ifBlank { "User-added local destination in $cleanCity." },
                "entryFeeInr" to entryFeeInr.coerceIn(0, 50000),
                "safetyTips" to safetyTips.trim().take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
