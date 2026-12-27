package com.example.data

import android.util.Base64
import com.example.BuildConfig
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException

private fun normalizeSupabaseBaseUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim().trimEnd('/')
    return when {
        trimmed.endsWith("/rest/v1", ignoreCase = true) -> trimmed.dropLast("/rest/v1".length).trimEnd('/')
        trimmed.endsWith("/storage/v1", ignoreCase = true) -> trimmed.dropLast("/storage/v1".length).trimEnd('/')
        else -> trimmed
    }
}

private fun extractHostName(baseUrl: String): String =
    try {
        URI(baseUrl).host.orEmpty().ifBlank { baseUrl }
    } catch (_: Exception) {
        baseUrl
    }

data class SupabaseProjectInfo(
    val projectName: String = BuildConfig.SUPABASE_PROJECT_NAME,
    val projectId: String = BuildConfig.SUPABASE_PROJECT_ID,
    val baseUrl: String = normalizeSupabaseBaseUrl(BuildConfig.SUPABASE_URL),
    val hostName: String = extractHostName(normalizeSupabaseBaseUrl(BuildConfig.SUPABASE_URL)),
    val restUrl: String = "${normalizeSupabaseBaseUrl(BuildConfig.SUPABASE_URL)}/rest/v1",
    val storageUrl: String = "${normalizeSupabaseBaseUrl(BuildConfig.SUPABASE_URL)}/storage/v1",
    val storageBucket: String = BuildConfig.SUPABASE_STORAGE_BUCKET,
)

sealed interface SupabaseConnectionState {
    data object Idle : SupabaseConnectionState
    data object NotConfigured : SupabaseConnectionState
    data object Checking : SupabaseConnectionState
    data object Syncing : SupabaseConnectionState
    data class Connected(
        val message: String,
        val storageReady: Boolean = false,
        val storageNote: String = "",
        val checkedAtMs: Long = System.currentTimeMillis(),
    ) : SupabaseConnectionState
    data class SchemaNeeded(val message: String) : SupabaseConnectionState
    data class Synced(
        val summary: String,
        val totalRecords: Int,
        val photosUploaded: Int = 0,
        val storageNote: String = "",
        val syncedAtMs: Long = System.currentTimeMillis(),
    ) : SupabaseConnectionState
    data class Error(val message: String) : SupabaseConnectionState
}

data class SupabasePayload(
    val profile: UserProfile?,
    val roster: List<UserProfile>,
    val shiftLogs: List<ShiftLog>,
    val safetyReports: List<SafetyReport>,
    val complianceChecks: List<ComplianceCheck>,
    val tools: List<ToolAsset>,
    val dispatches: List<SmeDispatch>,
    val blastReports: List<BlastReport> = emptyList(),
    val manpowerRecords: List<ManpowerRecord> = emptyList(),
    val workTasks: List<WorkTask> = emptyList(),
    val teamChat: List<TeamChatMessage> = emptyList(),
)

private data class PhotoUploadItem(
    val objectPath: String,
    val base64: String,
)

private data class StorageUploadResult(
    val uploadedCount: Int,
    val failedCount: Int,
    val note: String,
)

private data class TableSyncStep(
    val table: String,
    val rows: JSONArray,
    val chunkSize: Int,
)

class SupabaseClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build(),
) {
    val projectInfo = SupabaseProjectInfo()

    private val apiKey: String
        get() = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()

    fun isConfigured(): Boolean =
        apiKey.isNotBlank() &&
            apiKey != PLACEHOLDER_KEY &&
            !apiKey.startsWith("YOUR_", ignoreCase = true)

    suspend fun checkConnection(firebaseJwt: String? = null): SupabaseConnectionState =
        withContext(Dispatchers.IO) {
            if (!isConfigured()) {
                return@withContext SupabaseConnectionState.NotConfigured
            }
            val probeUrl = "${projectInfo.restUrl}/safety_reports?select=id&limit=1"
            try {
                val request = buildBaseRequest(probeUrl, firebaseJwt).get().build()
                httpClient.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string().orEmpty()
                    when {
                        response.isSuccessful -> {
                            val (storageReady, storageNote) = probeStorageBucket(firebaseJwt)
                            SupabaseConnectionState.Connected(
                                message = "Connected to ${projectInfo.hostName} · Database tables ready",
                                storageReady = storageReady,
                                storageNote = storageNote,
                            )
                        }
                        response.code == 404 -> {
                            val detail = extractErrorMessage(responseBody)
                            SupabaseConnectionState.SchemaNeeded(
                                message = "Host reachable (${projectInfo.hostName}), but tables are missing. Run updated supabase_schema.sql in SQL Editor.${detail}"
                            )
                        }
                        response.code == 401 || response.code == 403 -> {
                            val detail = extractErrorMessage(responseBody)
                            if (responseBody.contains("Invalid API key", ignoreCase = true)) {
                                SupabaseConnectionState.Error("Invalid SUPABASE_PUBLISHABLE_KEY in AI Studio Secrets.")
                            } else {
                                SupabaseConnectionState.SchemaNeeded(
                                    message = "Host reachable (HTTP ${response.code}). Enable Firebase Third-Party Auth & RLS policies in Supabase Dashboard.${detail}"
                                )
                            }
                        }
                        else -> {
                            val detail = extractErrorMessage(responseBody)
                            SupabaseConnectionState.Error("Supabase HTTP ${response.code} from ${projectInfo.hostName}.${detail}")
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (io: IOException) {
                SupabaseConnectionState.Error(describeNetworkError(io, "Connection failed"))
            } catch (e: Exception) {
                SupabaseConnectionState.Error("Connection error: ${e.localizedMessage ?: "Unknown error"}")
            }
        }

    suspend fun syncAll(
        payload: SupabasePayload,
        firebaseJwt: String? = null,
    ): SupabaseConnectionState = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext SupabaseConnectionState.NotConfigured
        }

        try {
            val members = buildList {
                if (payload.roster.isNotEmpty()) {
                    addAll(payload.roster)
                } else if (payload.profile != null) {
                    add(payload.profile)
                }
            }.distinctBy { it.id.ifBlank { it.userId } }

            val masterRows = buildMasterRegisterRows(
                shifts = payload.shiftLogs,
                safety = payload.safetyReports,
                compliance = payload.complianceChecks,
                tools = payload.tools,
                dispatches = payload.dispatches,
                blastReports = payload.blastReports,
                manpowerRecords = payload.manpowerRecords,
                workTasks = payload.workTasks,
            )

            // 1. Collect operational photos (never upload private Aadhaar/ID proof images)
            val photoItems = buildList {
                payload.safetyReports.forEach { r ->
                    if (r.id.isNotBlank() && r.photoBase64.isNotBlank()) {
                        add(PhotoUploadItem("safety/${sanitizeObjectKey(r.id)}.jpg", r.photoBase64))
                    }
                }
                payload.tools.forEach { t ->
                    if (t.id.isNotBlank() && t.photoBase64.isNotBlank()) {
                        add(PhotoUploadItem("tools/${sanitizeObjectKey(t.id)}.jpg", t.photoBase64))
                    }
                }
                payload.teamChat.forEach { m ->
                    if (m.id.isNotBlank() && m.photoBase64.isNotBlank()) {
                        add(PhotoUploadItem("team_chat/${sanitizeObjectKey(m.id)}.jpg", m.photoBase64))
                    }
                }
            }

            // 2. Upload operational photos to Supabase Storage first
            val storageResult = uploadPhotosToStorage(photoItems, firebaseJwt)
            val uploadedPaths = storageResult.uploadedCount

            // 3. Upsert all database tables in safe batches (smaller chunks for photo-bearing tables)
            val steps = listOf(
                TableSyncStep("org_members", members.toMembersJson(), 25),
                TableSyncStep("shift_logs", payload.shiftLogs.toShiftLogsJson(), 25),
                TableSyncStep("safety_reports", payload.safetyReports.toSafetyReportsJson(), 5),
                TableSyncStep("compliance_checks", payload.complianceChecks.toComplianceJson(), 25),
                TableSyncStep("tools", payload.tools.toToolsJson(), 5),
                TableSyncStep("dispatches", payload.dispatches.toDispatchesJson(), 25),
                TableSyncStep("blast_reports", payload.blastReports.toBlastReportsJson(), 25),
                TableSyncStep("manpower_records", payload.manpowerRecords.toManpowerJson(), 25),
                TableSyncStep("work_tasks", payload.workTasks.toWorkTasksJson(), 25),
                TableSyncStep("team_chat", payload.teamChat.toTeamChatJson(), 5),
                TableSyncStep("master_register", masterRows.toMasterRegisterJson(), 25),
            )

            var totalSynced = 0
            val parts = mutableListOf<String>()

            for (step in steps) {
                if (step.rows.length() == 0) continue
                val failureState = upsertTableBatched(step.table, step.rows, step.chunkSize, firebaseJwt)
                if (failureState != null) {
                    return@withContext failureState
                }
                totalSynced += step.rows.length()
                parts.add("${step.table}: ${step.rows.length()}")
            }

            if (totalSynced == 0 && uploadedPaths == 0) {
                val health = checkConnection(firebaseJwt)
                return@withContext if (health is SupabaseConnectionState.Connected) {
                    SupabaseConnectionState.Synced(
                        summary = "Connected to ${projectInfo.hostName} · No local records to push yet",
                        totalRecords = 0,
                        photosUploaded = 0,
                        storageNote = health.storageNote,
                    )
                } else {
                    health
                }
            }

            val summaryText = buildString {
                append("Synced $totalSynced rows")
                if (uploadedPaths > 0) append(" & $uploadedPaths photo(s) to Storage")
                if (parts.isNotEmpty()) append(" (${parts.joinToString(", ")})")
            }

            SupabaseConnectionState.Synced(
                summary = summaryText,
                totalRecords = totalSynced,
                photosUploaded = uploadedPaths,
                storageNote = storageResult.note,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (io: IOException) {
            SupabaseConnectionState.Error(describeNetworkError(io, "Sync failed"))
        } catch (e: Exception) {
            SupabaseConnectionState.Error("Sync failed: ${e.localizedMessage ?: "Unknown error"}")
        }
    }

    private fun probeStorageBucket(firebaseJwt: String?): Pair<Boolean, String> {
        val url = "${projectInfo.storageUrl}/object/list/${projectInfo.storageBucket}"
        val body = JSONObject().apply {
            put("prefix", "")
            put("limit", 1)
        }.toString().toRequestBody(JSON_MEDIA_TYPE)

        return try {
            val request = buildBaseRequest(url, firebaseJwt)
                .post(body)
                .build()
            httpClient.newCall(request).execute().use { response ->
                val respBody = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> true to "Storage bucket '${projectInfo.storageBucket}' ready"
                    response.code == 400 || response.code == 404 ->
                        false to "Bucket '${projectInfo.storageBucket}' missing. Run updated supabase_schema.sql in SQL Editor."
                    response.code == 401 || response.code == 403 ->
                        false to "Storage RLS blocked (HTTP ${response.code}). Add storage.objects policy for '${projectInfo.storageBucket}'.${extractErrorMessage(respBody)}"
                    else ->
                        false to "Storage check HTTP ${response.code}.${extractErrorMessage(respBody)}"
                }
            }
        } catch (_: IOException) {
            false to "Storage check skipped (network error)"
        }
    }

    private fun uploadPhotosToStorage(
        items: List<PhotoUploadItem>,
        firebaseJwt: String?,
    ): StorageUploadResult {
        if (items.isEmpty()) {
            return StorageUploadResult(0, 0, "No operational photos queued for Storage")
        }

        var uploaded = 0
        var failed = 0
        var lastError = ""

        for (item in items) {
            val bytes = decodeImageBytes(item.base64)
            if (bytes == null || bytes.isEmpty()) {
                failed++
                continue
            }
            val url = "${projectInfo.storageUrl}/object/${projectInfo.storageBucket}/${item.objectPath}"
            val request = buildStorageRequest(url, firebaseJwt)
                .addHeader("x-upsert", "true")
                .post(bytes.toRequestBody(JPEG_MEDIA_TYPE))
                .build()

            try {
                httpClient.newCall(request).execute().use { response ->
                    val respBody = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        uploaded++
                    } else {
                        failed++
                        lastError = when (response.code) {
                            400, 404 -> "Bucket '${projectInfo.storageBucket}' missing — run supabase_schema.sql"
                            401, 403 -> "Storage RLS blocked (HTTP ${response.code}) — add storage.objects policy"
                            else -> "Storage HTTP ${response.code}${extractErrorMessage(respBody)}"
                        }
                        // Abort remaining uploads quickly if bucket itself is missing or unauthorized
                        if (response.code == 400 || response.code == 401 || response.code == 403 || response.code == 404) {
                            return StorageUploadResult(
                                uploadedCount = uploaded,
                                failedCount = items.size - uploaded,
                                note = lastError
                            )
                        }
                    }
                }
            } catch (io: IOException) {
                return StorageUploadResult(
                    uploadedCount = uploaded,
                    failedCount = items.size - uploaded,
                    note = describeNetworkError(io, "Storage upload failed")
                )
            }
        }

        val note = when {
            failed == 0 -> "Uploaded $uploaded photo(s) to bucket '${projectInfo.storageBucket}'"
            uploaded > 0 -> "Uploaded $uploaded photo(s), $failed skipped ($lastError)"
            else -> "Storage upload skipped: $lastError"
        }
        return StorageUploadResult(uploaded, failed, note)
    }

    private fun upsertTableBatched(
        tableName: String,
        rows: JSONArray,
        chunkSize: Int,
        firebaseJwt: String?,
    ): SupabaseConnectionState? {
        require(ALLOWED_TABLES.contains(tableName)) { "Unexpected table name" }
        val step = chunkSize.coerceAtLeast(1)
        var offset = 0
        while (offset < rows.length()) {
            val end = (offset + step).coerceAtMost(rows.length())
            val batch = JSONArray()
            for (i in offset until end) {
                batch.put(rows.getJSONObject(i))
            }
            val failure = upsertTableChunk(tableName, batch, firebaseJwt)
            if (failure != null) return failure
            offset = end
        }
        return null
    }

    private fun upsertTableChunk(
        tableName: String,
        rows: JSONArray,
        firebaseJwt: String?,
    ): SupabaseConnectionState? {
        val url = "${projectInfo.restUrl}/$tableName?on_conflict=id"
        val body = rows.toString().toRequestBody(JSON_MEDIA_TYPE)
        val request = buildBaseRequest(url, firebaseJwt)
            .addHeader("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(body)
            .build()

        httpClient.newCall(request).execute().use { response ->
            val respBody = response.body?.string().orEmpty()
            return when {
                response.isSuccessful -> null
                response.code == 404 -> SupabaseConnectionState.SchemaNeeded(
                    "Table '$tableName' missing. Run updated supabase_schema.sql in Supabase SQL Editor.${extractErrorMessage(respBody)}"
                )
                response.code == 401 || response.code == 403 -> SupabaseConnectionState.SchemaNeeded(
                    "Blocked by Supabase RLS on '$tableName' (HTTP ${response.code}). Enable Firebase Auth & RLS policies.${extractErrorMessage(respBody)}"
                )
                response.code == 413 -> SupabaseConnectionState.Error(
                    "Payload too large on '$tableName' (HTTP 413). Photos are too big for a single request."
                )
                else -> SupabaseConnectionState.Error(
                    "Sync failed on '$tableName' (HTTP ${response.code}).${extractErrorMessage(respBody)}"
                )
            }
        }
    }

    private fun buildBaseRequest(url: String, firebaseJwt: String?): Request.Builder {
        require(url.startsWith(projectInfo.baseUrl) && url.startsWith("https://")) {
            "Refusing request outside configured Supabase host"
        }
        val builder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Accept", "application/json")
            .addHeader("Content-Type", "application/json")
        attachBearerHeader(builder, firebaseJwt)
        return builder
    }

    private fun buildStorageRequest(url: String, firebaseJwt: String?): Request.Builder {
        require(url.startsWith(projectInfo.baseUrl) && url.startsWith("https://")) {
            "Refusing request outside configured Supabase host"
        }
        val builder = Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Content-Type", "image/jpeg")
        attachBearerHeader(builder, firebaseJwt)
        return builder
    }

    private fun attachBearerHeader(builder: Request.Builder, firebaseJwt: String?) {
        val bearer = when {
            !firebaseJwt.isNullOrBlank() -> firebaseJwt
            apiKey.startsWith("eyJ") -> apiKey
            else -> null
        }
        if (bearer != null) {
            builder.addHeader("Authorization", "Bearer $bearer")
        }
    }

    private fun describeNetworkError(io: IOException, prefix: String): String = when (io) {
        is UnknownHostException ->
            "$prefix: Cannot resolve host '${projectInfo.hostName}'. Check internet, Private DNS/VPN, or verify the Supabase project isn't paused."
        is SocketTimeoutException ->
            "$prefix: Timed out connecting to '${projectInfo.hostName}'. Check network speed and retry."
        is ConnectException ->
            "$prefix: Unable to reach '${projectInfo.hostName}'. Check internet or firewall settings."
        is SSLException ->
            "$prefix: Secure TLS error with '${projectInfo.hostName}'. Verify device date/time and network."
        else ->
            "$prefix: ${io.localizedMessage ?: "Network error — check internet connection"}"
    }

    private fun extractErrorMessage(body: String): String {
        if (body.isBlank()) return ""
        val parsed = try {
            val json = JSONObject(body)
            listOf("message", "error_description", "error", "hint")
                .firstNotNullOfOrNull { key -> json.optString(key).takeIf { it.isNotBlank() } }
        } catch (_: Exception) {
            body.trim().take(120)
        }
        return if (parsed.isNullOrBlank()) "" else " (${parsed.take(140)})"
    }

    private fun decodeImageBytes(rawBase64: String): ByteArray? = try {
        val clean = rawBase64.substringAfter("base64,", rawBase64).trim()
        Base64.decode(clean, Base64.DEFAULT)
    } catch (_: Exception) {
        null
    }

    private fun sanitizeObjectKey(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80).ifBlank { "item" }

    private fun List<UserProfile>.toMembersJson(): JSONArray = JSONArray().apply {
        forEach { m ->
            val rowId = m.id.ifBlank { m.userId }
            if (rowId.isBlank()) return@forEach
            put(
                JSONObject().apply {
                    put("id", rowId)
                    put("user_id", m.userId.ifBlank { rowId })
                    put("display_name", m.displayName)
                    put("email", m.email)
                    put("role", m.role)
                    put("employee_code", m.employeeCode)
                    put("assigned_zone", m.assignedZone)
                    put("shift_preference", m.shiftPreference)
                    put("created_at", formatIsoUtc(m.createdAt))
                    put("updated_at", formatIsoUtc(m.updatedAt))
                }
            )
        }
    }

    private fun List<ShiftLog>.toShiftLogsJson(): JSONArray = JSONArray().apply {
        forEach { s ->
            if (s.id.isBlank()) return@forEach
            put(
                JSONObject().apply {
                    put("id", s.id)
                    put("user_id", s.userId)
                    put("member_name", s.memberName)
                    put("employee_code", s.employeeCode)
                    put("shift", s.shift)
                    put("zone", s.zone)
                    put("shift_date", s.shiftDate)
                    put("ppe_confirmed", s.ppeConfirmed)
                    put("status", s.status)
                    put("notes", s.notes)
                    put("created_at", formatIsoUtc(s.createdAt))
                    put("updated_at", formatIsoUtc(s.updatedAt))
                }
            )
        }
    }

    private fun List<SafetyReport>.toSafetyReportsJson(): JSONArray = JSONArray().apply {
        forEach { r ->
            if (r.id.isBlank()) return@forEach
            put(
                JSONObject().apply {
                    put("id", r.id)
                    put("user_id", r.userId)
                    put("reporter_name", r.reporterName)
                    put("report_type", r.reportType)
                    put("severity", r.severity)
                    put("location", r.location)
                    put("title", r.title)
                    put("description", r.description)
                    put("immediate_action", r.immediateAction)
                    put("supervisor_note", r.supervisorNote)
                    put("target_date", r.targetDate)
                    put("photo_base64", r.photoBase64)
                    put("photo_caption", r.photoCaption)
                    put("status", r.status)
                    put("created_at", formatIsoUtc(r.createdAt))
                    put("updated_at", formatIsoUtc(r.updatedAt))
                }
            )
        }
    }

    private fun List<ComplianceCheck>.toComplianceJson(): JSONArray = JSONArray().apply {
        forEach { c ->
            if (c.id.isBlank()) return@forEach
            put(
                JSONObject().apply {
                    put("id", c.id)
                    put("user_id", c.userId)
                    put("inspector_name", c.inspectorName)
                    put("category", c.category)
                    put("site_location", c.siteLocation)
                    put("permit_ref", c.permitRef)
                    put("passed_count", c.passedCount)
                    put("total_count", c.totalCount)
                    put("status", c.status)
                    put("notes", c.notes)
                    put("verifier_note", c.verifierNote)
                    put("created_at", formatIsoUtc(c.createdAt))
                    put("updated_at", formatIsoUtc(c.updatedAt))
                }
            )
        }
    }

    private fun List<ToolAsset>.toToolsJson(): JSONArray = JSONArray().apply {
        forEach { t ->
            if (t.id.isBlank()) return@forEach
            put(
                JSONObject().apply {
                    put("id", t.id)
                    put("user_id", t.userId)
                    put("asset_code", t.assetCode)
                    put("tool_name", t.toolName)
                    put("category", t.category)
                    put("tag_status", t.tagStatus)
                    put("assigned_site", t.assignedSite)
                    put("assigned_to", t.assignedTo)
                    put("last_inspected_by", t.lastInspectedBy)
                    put("condition_note", t.conditionNote)
                    put("next_due_date", t.nextDueDate)
                    put("photo_base64", t.photoBase64)
                    put("photo_caption", t.photoCaption)
                    put("created_at", formatIsoUtc(t.createdAt))
                    put("updated_at", formatIsoUtc(t.updatedAt))
                }
            )
        }
    }

    private fun List<SmeDispatch>.toDispatchesJson(): JSONArray = JSONArray().apply {
        forEach { d ->
            if (d.id.isBlank()) return@forEach
            put(
                JSONObject().apply {
                    put("id", d.id)
                    put("user_id", d.userId)
                    put("operator_name", d.operatorName)
                    put("trip_code", d.tripCode)
                    put("vehicle_no", d.vehicleNo)
                    put("mine_site", d.mineSite)
                    put("bench_code", d.benchCode)
                    put("driver_name", d.driverName)
                    put("product_grade", d.productGrade)
                    put("quantity_tonnes", d.quantityTonnes)
                    put("escort_verified", d.escortVerified)
                    put("status", d.status)
                    put("notes", d.notes)
                    put("created_at", formatIsoUtc(d.createdAt))
                    put("updated_at", formatIsoUtc(d.updatedAt))
                }
            )
        }
    }

    private fun List<BlastReport>.toBlastReportsJson(): JSONArray = JSONArray().apply {
        forEach { b ->
            if (b.id.isBlank()) return@forEach
            put(
                JSONObject().apply {
                    put("id", b.id)
                    put("user_id", b.userId)
                    put("reporter_name", b.reporterName)
                    put("blast_date", b.blastDate)
                    put("mine_site", b.mineSite)
                    put("bench_code", b.benchCode)
                    put("supplied_tonnes", b.suppliedTonnes)
                    put("blasted_tonnes", b.blastedTonnes)
                    put("sales_tonnes", b.salesTonnes)
                    put("sale_amount_inr", b.saleAmountInr)
                    put("invoice_no", b.invoiceNo)
                    put("invoice_date", b.invoiceDate)
                    put("grn_no", b.grnNo)
                    put("payment_status", b.paymentStatus)
                    put("payment_ref", b.paymentRef)
                    put("notes", b.notes)
                    put("created_at", formatIsoUtc(b.createdAt))
                    put("updated_at", formatIsoUtc(b.updatedAt))
                }
            )
        }
    }

    private fun List<ManpowerRecord>.toManpowerJson(): JSONArray = JSONArray().apply {
        forEach { m ->
            if (m.id.isBlank()) return@forEach
            put(
                JSONObject().apply {
                    put("id", m.id)
                    put("user_id", m.userId)
                    put("employee_name", m.employeeName)
                    put("employee_code", m.employeeCode)
                    put("designation", m.designation)
                    put("phone", m.phone)
                    put("assigned_zone", m.assignedZone)
                    put("joining_date", m.joiningDate)
                    put("pay_month", m.payMonth)
                    put("uan_pf_no", m.uanPfNo)
                    put("esic_no", m.esicNo)
                    put("days_present", m.daysPresent)
                    put("total_month_days", m.totalMonthDays)
                    put("gross_pay_inr", m.grossPayInr)
                    put("pf_contribution_inr", m.pfContributionInr)
                    put("esi_contribution_inr", m.esiContributionInr)
                    put("net_pay_inr", m.netPayInr)
                    put("payment_status", m.paymentStatus)
                    put("employment_status", m.employmentStatus)
                    put("exit_date", m.exitDate)
                    put("no_dues_cleared", m.noDuesCleared)
                    put("fnf_status", m.fnfStatus)
                    put("fnf_amount_inr", m.fnfAmountInr)
                    put("remarks", m.remarks)
                    put("created_at", formatIsoUtc(m.createdAt))
                    put("updated_at", formatIsoUtc(m.updatedAt))
                }
            )
        }
    }

    private fun List<WorkTask>.toWorkTasksJson(): JSONArray = JSONArray().apply {
        forEach { w ->
            if (w.id.isBlank()) return@forEach
            put(
                JSONObject().apply {
                    put("id", w.id)
                    put("user_id", w.userId)
                    put("assigned_by_name", w.assignedByName)
                    put("assignee_name", w.assigneeName)
                    put("assignee_email", w.assigneeEmail)
                    put("title", w.title)
                    put("instructions", w.instructions)
                    put("frequency", w.frequency)
                    put("priority", w.priority)
                    put("due_date", w.dueDate)
                    put("notice_flag", w.noticeFlag)
                    put("status", w.status)
                    put("created_at", formatIsoUtc(w.createdAt))
                    put("updated_at", formatIsoUtc(w.updatedAt))
                }
            )
        }
    }

    private fun List<TeamChatMessage>.toTeamChatJson(): JSONArray = JSONArray().apply {
        forEach { c ->
            if (c.id.isBlank()) return@forEach
            val storagePath = if (c.photoBase64.isNotBlank()) "team_chat/${sanitizeObjectKey(c.id)}.jpg" else ""
            put(
                JSONObject().apply {
                    put("id", c.id)
                    put("user_id", c.userId)
                    put("sender_name", c.senderName)
                    put("sender_job_role", c.senderJobRole)
                    put("message_type", c.messageType)
                    put("message_text", c.messageText)
                    put("photo_base64", c.photoBase64)
                    put("storage_path", storagePath)
                    put("resolved", c.resolved)
                    put("admin_reply", c.adminReply)
                    put("created_at", formatIsoUtc(c.createdAt))
                    put("updated_at", formatIsoUtc(c.updatedAt))
                }
            )
        }
    }

    private fun List<MasterRegisterRow>.toMasterRegisterJson(): JSONArray = JSONArray().apply {
        forEach { row ->
            if (row.id.isBlank()) return@forEach
            put(
                JSONObject().apply {
                    put("id", row.id)
                    put("user_id", row.userId)
                    put("module", row.module.code)
                    put("record_date", row.recordDate)
                    put("member_name", row.memberName)
                    put("zone_site", row.zoneSite)
                    put("ref_title", row.refTitle)
                    put("status", row.status)
                    put("priority_or_tag", row.priorityOrTag)
                    put("details_notes", row.detailsNotes)
                    put("photo_attached", row.photoAttached)
                    put("updated_at", row.updatedAtIsoUtc)
                }
            )
        }
    }

    private fun formatIsoUtc(ts: Timestamp?): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(ts?.toDate() ?: java.util.Date())
    }

    private companion object {
        const val PLACEHOLDER_KEY = "YOUR_SUPABASE_PUBLISHABLE_KEY"
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val JPEG_MEDIA_TYPE = "image/jpeg".toMediaType()
        val ALLOWED_TABLES = setOf(
            "org_members",
            "shift_logs",
            "safety_reports",
            "compliance_checks",
            "tools",
            "dispatches",
            "blast_reports",
            "manpower_records",
            "work_tasks",
            "team_chat",
            "master_register",
        )
    }
}
