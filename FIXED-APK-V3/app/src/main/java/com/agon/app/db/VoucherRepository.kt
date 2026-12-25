package com.agon.app.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.agon.app.model.Voucher
import com.agon.app.model.VoucherProfile
import com.agon.app.model.VoucherStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.util.Locale

sealed class VoucherAuthResult {
    data class Success(val voucher: Voucher) : VoucherAuthResult()
    object NotFound : VoucherAuthResult()
    object ExpiredOrRevoked : VoucherAuthResult()
    data class DeviceMismatch(val boundDevice: String, val requestingDevice: String) : VoucherAuthResult()
}

class VoucherRepository(context: Context) {

    private val dbHelper = VoucherDatabaseHelper(context)
    private val random = SecureRandom()

    private val _vouchersFlow = MutableStateFlow<List<Voucher>>(emptyList())
    val vouchersFlow: StateFlow<List<Voucher>> = _vouchersFlow.asStateFlow()

    private val _profilesFlow = MutableStateFlow<List<VoucherProfile>>(emptyList())
    val profilesFlow: StateFlow<List<VoucherProfile>> = _profilesFlow.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        val vouchers = getAllVouchersSync()
        _vouchersFlow.value = vouchers
        val profiles = getAllProfilesSync()
        _profilesFlow.value = profiles
    }

    fun getAllVouchersSync(): List<Voucher> {
        val list = mutableListOf<Voucher>()
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            null, null, null, null, null,
            "${VoucherDatabaseHelper.COL_ID} DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(dbHelper.cursorToVoucher(it))
            }
        }
        return list
    }

    fun getAllProfilesSync(): List<VoucherProfile> {
        val list = mutableListOf<VoucherProfile>()
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            VoucherDatabaseHelper.TABLE_PROFILES,
            null, null, null, null, null,
            "${VoucherDatabaseHelper.COL_PROF_NAME} ASC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(dbHelper.cursorToProfile(it))
            }
        }
        return list
    }

    fun getProfileById(id: String): VoucherProfile? {
        return getAllProfilesSync().firstOrNull { it.id == id }
    }

    fun getVoucherByCode(code: String): Voucher? {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            null,
            "${VoucherDatabaseHelper.COL_CODE} = ? COLLATE NOCASE",
            arrayOf(code.trim()),
            null, null, null
        )
        return cursor.use {
            if (it.moveToFirst()) dbHelper.cursorToVoucher(it) else null
        }
    }

    fun getActiveVoucherByIpOrMac(ip: String?, mac: String?): Voucher? {
        val db = dbHelper.readableDatabase
        val selection = StringBuilder("${VoucherDatabaseHelper.COL_STATUS} = ?")
        val args = mutableListOf(VoucherStatus.ACTIVE.name)

        if (!ip.isNullOrBlank() && !mac.isNullOrBlank()) {
            selection.append(" AND (${VoucherDatabaseHelper.COL_BOUND_IP} = ? OR ${VoucherDatabaseHelper.COL_BOUND_MAC} = ?)")
            args.add(ip)
            args.add(mac)
        } else if (!ip.isNullOrBlank()) {
            selection.append(" AND ${VoucherDatabaseHelper.COL_BOUND_IP} = ?")
            args.add(ip)
        } else if (!mac.isNullOrBlank()) {
            selection.append(" AND ${VoucherDatabaseHelper.COL_BOUND_MAC} = ?")
            args.add(mac)
        }

        val cursor = db.query(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            null,
            selection.toString(),
            args.toTypedArray(),
            null, null,
            "${VoucherDatabaseHelper.COL_ACTIVATED_TIME} DESC"
        )
        return cursor.use {
            if (it.moveToFirst()) dbHelper.cursorToVoucher(it) else null
        }
    }

    suspend fun insertVoucher(voucher: Voucher): Long = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put(VoucherDatabaseHelper.COL_CODE, voucher.code.uppercase(Locale.ROOT))
            put(VoucherDatabaseHelper.COL_PROFILE_NAME, voucher.profileName)
            put(VoucherDatabaseHelper.COL_TIME_LIMIT_MINS, voucher.timeLimitMinutes)
            put(VoucherDatabaseHelper.COL_DATA_LIMIT_MB, voucher.dataLimitMb)
            put(VoucherDatabaseHelper.COL_DOWN_SPEED_KBPS, voucher.downloadSpeedKbps)
            put(VoucherDatabaseHelper.COL_UP_SPEED_KBPS, voucher.uploadSpeedKbps)
            put(VoucherDatabaseHelper.COL_SIMULTANEOUS_DEVICES, voucher.simultaneousDevices)
            put(VoucherDatabaseHelper.COL_STATUS, voucher.status.name)
            put(VoucherDatabaseHelper.COL_CREATED_TIME, voucher.createdTimestamp)
            put(VoucherDatabaseHelper.COL_ACTIVATED_TIME, voucher.activatedTimestamp)
            put(VoucherDatabaseHelper.COL_EXPIRY_TIME, voucher.expiryTimestamp)
            put(VoucherDatabaseHelper.COL_USED_BYTES_DOWN, voucher.usedBytesDown)
            put(VoucherDatabaseHelper.COL_USED_BYTES_UP, voucher.usedBytesUp)
            put(VoucherDatabaseHelper.COL_USED_TIME_SECS, voucher.usedTimeSeconds)
            put(VoucherDatabaseHelper.COL_BOUND_IP, voucher.boundIp)
            put(VoucherDatabaseHelper.COL_BOUND_MAC, voucher.boundMac)
            put(VoucherDatabaseHelper.COL_CUSTOMER_NOTES, voucher.customerNotes)
        }
        val id = db.insertWithOnConflict(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            null,
            cv,
            android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE
        )
        refreshAll()
        id
    }

    suspend fun generateBatchVouchers(
        count: Int,
        profile: VoucherProfile,
        prefix: String = "MT-",
        codeLength: Int = 6,
        notes: String = ""
    ): List<Voucher> = withContext(Dispatchers.IO) {
        val generated = mutableListOf<Voucher>()
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            for (i in 0 until count) {
                val sb = StringBuilder(prefix)
                for (c in 0 until codeLength) {
                    sb.append(chars[random.nextInt(chars.length)])
                }
                val code = sb.toString()
                val voucher = Voucher(
                    code = code,
                    profileName = profile.name,
                    timeLimitMinutes = profile.timeLimitMinutes,
                    dataLimitMb = profile.dataLimitMb,
                    downloadSpeedKbps = profile.downloadSpeedKbps,
                    uploadSpeedKbps = profile.uploadSpeedKbps,
                    status = VoucherStatus.UNUSED,
                    customerNotes = notes.ifBlank { "Batch created ${System.currentTimeMillis()}" }
                )
                val cv = ContentValues().apply {
                    put(VoucherDatabaseHelper.COL_CODE, voucher.code)
                    put(VoucherDatabaseHelper.COL_PROFILE_NAME, voucher.profileName)
                    put(VoucherDatabaseHelper.COL_TIME_LIMIT_MINS, voucher.timeLimitMinutes)
                    put(VoucherDatabaseHelper.COL_DATA_LIMIT_MB, voucher.dataLimitMb)
                    put(VoucherDatabaseHelper.COL_DOWN_SPEED_KBPS, voucher.downloadSpeedKbps)
                    put(VoucherDatabaseHelper.COL_UP_SPEED_KBPS, voucher.uploadSpeedKbps)
                    put(VoucherDatabaseHelper.COL_SIMULTANEOUS_DEVICES, 1)
                    put(VoucherDatabaseHelper.COL_STATUS, voucher.status.name)
                    put(VoucherDatabaseHelper.COL_CREATED_TIME, voucher.createdTimestamp)
                    put(VoucherDatabaseHelper.COL_CUSTOMER_NOTES, voucher.customerNotes)
                }
                val id = db.insert(VoucherDatabaseHelper.TABLE_VOUCHERS, null, cv)
                generated.add(voucher.copy(id = id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        refreshAll()
        generated
    }

    /**
     * Validates voucher and binds it to the requesting device.
     * Rejects login if the voucher is already bound to another device.
     */
    suspend fun validateAndActivateVoucher(
        code: String,
        clientIp: String,
        clientMac: String? = null
    ): VoucherAuthResult = withContext(Dispatchers.IO) {
        val voucher = getVoucherByCode(code) ?: return@withContext VoucherAuthResult.NotFound

        if (voucher.isExpired || voucher.status == VoucherStatus.EXPIRED || voucher.status == VoucherStatus.REVOKED) {
            return@withContext VoucherAuthResult.ExpiredOrRevoked
        }

        val cleanMac = clientMac?.trim()?.uppercase(Locale.ROOT)
        val hasRealMac = !cleanMac.isNullOrBlank() && cleanMac != "AUTO" && cleanMac != "AUTO-BOUND" && cleanMac.contains(":")

        // Device lock enforcement: reject if user/voucher is already tied to another device
        val boundMac = voucher.boundMac?.trim()?.uppercase(Locale.ROOT)
        val isMacBound = !boundMac.isNullOrBlank() && boundMac != "AUTO" && boundMac != "AUTO-BOUND" && boundMac.contains(":")

        if (isMacBound) {
            if (hasRealMac) {
                if (!boundMac.equals(cleanMac, ignoreCase = true)) {
                    // Rejection: MAC address mismatch with bound device
                    return@withContext VoucherAuthResult.DeviceMismatch(
                        boundDevice = boundMac.orEmpty(),
                        requestingDevice = cleanMac.orEmpty()
                    )
                }
            } else if (!voucher.boundIp.isNullOrBlank() && voucher.boundIp != clientIp) {
                // Rejection: MAC was bound and requesting from different IP with unresolvable MAC
                return@withContext VoucherAuthResult.DeviceMismatch(
                    boundDevice = voucher.boundIp.orEmpty(),
                    requestingDevice = clientIp
                )
            }
        } else if (!voucher.boundIp.isNullOrBlank() && voucher.boundIp != clientIp && voucher.simultaneousDevices <= 1) {
            // Rejection: Single-device voucher already bound to another IP address
            if (voucher.status == VoucherStatus.ACTIVE || voucher.activatedTimestamp != null) {
                return@withContext VoucherAuthResult.DeviceMismatch(
                    boundDevice = voucher.boundIp.orEmpty(),
                    requestingDevice = clientIp
                )
            }
        }

        val now = System.currentTimeMillis()
        val expiryTime = if (voucher.timeLimitMinutes > 0) {
            voucher.expiryTimestamp ?: (now + (voucher.timeLimitMinutes * 60L * 1000L))
        } else null

        val effectiveMac = if (hasRealMac) cleanMac else (voucher.boundMac ?: "AUTO-BOUND")
        val updated = voucher.copy(
            status = VoucherStatus.ACTIVE,
            activatedTimestamp = voucher.activatedTimestamp ?: now,
            expiryTimestamp = expiryTime,
            boundIp = clientIp,
            boundMac = effectiveMac
        )

        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put(VoucherDatabaseHelper.COL_STATUS, updated.status.name)
            put(VoucherDatabaseHelper.COL_ACTIVATED_TIME, updated.activatedTimestamp)
            put(VoucherDatabaseHelper.COL_EXPIRY_TIME, updated.expiryTimestamp)
            put(VoucherDatabaseHelper.COL_BOUND_IP, updated.boundIp)
            put(VoucherDatabaseHelper.COL_BOUND_MAC, updated.boundMac)
        }
        db.update(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            cv,
            "${VoucherDatabaseHelper.COL_CODE} = ? COLLATE NOCASE",
            arrayOf(voucher.code)
        )
        refreshAll()
        VoucherAuthResult.Success(updated)
    }

    suspend fun activateVoucher(code: String, clientIp: String, clientMac: String): Voucher? = withContext(Dispatchers.IO) {
        when (val res = validateAndActivateVoucher(code, clientIp, clientMac)) {
            is VoucherAuthResult.Success -> res.voucher
            else -> null
        }
    }

    suspend fun updateVoucherUsage(
        code: String,
        deltaBytesDown: Long,
        deltaBytesUp: Long,
        deltaSeconds: Long
    ): Voucher? = withContext(Dispatchers.IO) {
        val voucher = getVoucherByCode(code) ?: return@withContext null

        val newDown = voucher.usedBytesDown + deltaBytesDown
        val newUp = voucher.usedBytesUp + deltaBytesUp
        val newTime = voucher.usedTimeSeconds + deltaSeconds

        var newStatus = voucher.status

        // Check time limit
        if (voucher.timeLimitMinutes > 0 && newTime >= (voucher.timeLimitMinutes * 60L)) {
            newStatus = VoucherStatus.EXPIRED
        }
        // Check data limit
        val totalMb = (newDown + newUp) / (1024 * 1024)
        if (voucher.dataLimitMb > 0 && totalMb >= voucher.dataLimitMb) {
            newStatus = VoucherStatus.EXPIRED
        }
        // Check expiry date
        if (voucher.expiryTimestamp != null && System.currentTimeMillis() >= voucher.expiryTimestamp) {
            newStatus = VoucherStatus.EXPIRED
        }

        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put(VoucherDatabaseHelper.COL_USED_BYTES_DOWN, newDown)
            put(VoucherDatabaseHelper.COL_USED_BYTES_UP, newUp)
            put(VoucherDatabaseHelper.COL_USED_TIME_SECS, newTime)
            put(VoucherDatabaseHelper.COL_STATUS, newStatus.name)
        }
        db.update(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            cv,
            "${VoucherDatabaseHelper.COL_CODE} = ?",
            arrayOf(code)
        )
        refreshAll()
        voucher.copy(
            usedBytesDown = newDown,
            usedBytesUp = newUp,
            usedTimeSeconds = newTime,
            status = newStatus
        )
    }

    /** Live per-client speed change: persisted so the limit survives re-login. */
    suspend fun updateVoucherSpeeds(code: String, downloadKbps: Int, uploadKbps: Int): Boolean = withContext(Dispatchers.IO) {
        val voucher = getVoucherByCode(code) ?: return@withContext false
        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put(VoucherDatabaseHelper.COL_DOWN_SPEED_KBPS, downloadKbps)
            put(VoucherDatabaseHelper.COL_UP_SPEED_KBPS, uploadKbps)
        }
        val rows = db.update(
            VoucherDatabaseHelper.TABLE_VOUCHERS, cv,
            "${VoucherDatabaseHelper.COL_CODE} = ? COLLATE NOCASE", arrayOf(voucher.code)
        )
        refreshAll()
        rows > 0
    }

    /** Disconnect without destroying the voucher: PAUSED keeps remaining time/data usable. */
    suspend fun pauseVoucher(code: String): Boolean = withContext(Dispatchers.IO) {
        val voucher = getVoucherByCode(code) ?: return@withContext false
        if (voucher.status != VoucherStatus.ACTIVE) return@withContext false
        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put(VoucherDatabaseHelper.COL_STATUS, VoucherStatus.PAUSED.name)
        }
        val rows = db.update(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            cv,
            "${VoucherDatabaseHelper.COL_CODE} = ? COLLATE NOCASE",
            arrayOf(voucher.code)
        )
        refreshAll()
        rows > 0
    }

    suspend fun revokeVoucher(code: String): Boolean = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put(VoucherDatabaseHelper.COL_STATUS, VoucherStatus.REVOKED.name)
        }
        val rows = db.update(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            cv,
            "${VoucherDatabaseHelper.COL_CODE} = ?",
            arrayOf(code)
        )
        refreshAll()
        rows > 0
    }

    suspend fun deleteVoucher(id: Long): Boolean = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val rows = db.delete(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            "${VoucherDatabaseHelper.COL_ID} = ?",
            arrayOf(id.toString())
        )
        refreshAll()
        rows > 0
    }

    suspend fun deleteAllVouchers(): Boolean = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val rows = db.delete(VoucherDatabaseHelper.TABLE_VOUCHERS, null, null)
        refreshAll()
        rows > 0
    }

    suspend fun extendVoucherTime(code: String, additionalMinutes: Int): Boolean = withContext(Dispatchers.IO) {
        val voucher = getVoucherByCode(code) ?: return@withContext false
        val newLimit = voucher.timeLimitMinutes + additionalMinutes
        val newExpiry = if (voucher.expiryTimestamp != null) {
            voucher.expiryTimestamp + (additionalMinutes * 60L * 1000L)
        } else null

        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put(VoucherDatabaseHelper.COL_TIME_LIMIT_MINS, newLimit)
            if (newExpiry != null) put(VoucherDatabaseHelper.COL_EXPIRY_TIME, newExpiry)
            if (voucher.status == VoucherStatus.EXPIRED) {
                put(VoucherDatabaseHelper.COL_STATUS, VoucherStatus.ACTIVE.name)
            }
        }
        val rows = db.update(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            cv,
            "${VoucherDatabaseHelper.COL_CODE} = ?",
            arrayOf(code)
        )
        refreshAll()
        rows > 0
    }

    /**
     * Full edit of an existing voucher's settings (profile, time/data limits, speeds,
     * simultaneous devices, status and notes). Used by both the in-app Voucher Edit
     * dialog and the web Admin Panel's voucher edit page - both call this exact same
     * method so changes are always in sync no matter where the edit was made.
     */
    suspend fun editVoucher(
        code: String,
        profileName: String,
        timeLimitMinutes: Int,
        dataLimitMb: Long,
        downloadSpeedKbps: Int,
        uploadSpeedKbps: Int,
        simultaneousDevices: Int,
        status: VoucherStatus,
        customerNotes: String
    ): Boolean = withContext(Dispatchers.IO) {
        val voucher = getVoucherByCode(code) ?: return@withContext false

        // If the voucher was already activated, recompute its absolute expiry timestamp
        // based on the (possibly changed) time limit so extending/shrinking time takes effect
        // immediately instead of waiting for the next activation.
        val newExpiry: Long? = when {
            timeLimitMinutes <= 0 -> null
            voucher.activatedTimestamp != null -> voucher.activatedTimestamp + (timeLimitMinutes * 60L * 1000L)
            else -> voucher.expiryTimestamp
        }

        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put(VoucherDatabaseHelper.COL_PROFILE_NAME, profileName)
            put(VoucherDatabaseHelper.COL_TIME_LIMIT_MINS, timeLimitMinutes)
            put(VoucherDatabaseHelper.COL_DATA_LIMIT_MB, dataLimitMb)
            put(VoucherDatabaseHelper.COL_DOWN_SPEED_KBPS, downloadSpeedKbps)
            put(VoucherDatabaseHelper.COL_UP_SPEED_KBPS, uploadSpeedKbps)
            put(VoucherDatabaseHelper.COL_SIMULTANEOUS_DEVICES, simultaneousDevices)
            put(VoucherDatabaseHelper.COL_STATUS, status.name)
            put(VoucherDatabaseHelper.COL_CUSTOMER_NOTES, customerNotes)
            if (newExpiry != null) {
                put(VoucherDatabaseHelper.COL_EXPIRY_TIME, newExpiry)
            } else {
                putNull(VoucherDatabaseHelper.COL_EXPIRY_TIME)
            }
        }
        val rows = db.update(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            cv,
            "${VoucherDatabaseHelper.COL_CODE} = ?",
            arrayOf(code)
        )
        refreshAll()
        rows > 0
    }

    /**
     * Adds extra data quota (in MB) to an existing voucher, un-expiring it if it had
     * already run out of data. Mirrors [extendVoucherTime] but for the data dimension.
     */
    suspend fun extendVoucherData(code: String, additionalMb: Long): Boolean = withContext(Dispatchers.IO) {
        val voucher = getVoucherByCode(code) ?: return@withContext false
        val newLimit = if (voucher.dataLimitMb <= 0) voucher.dataLimitMb else voucher.dataLimitMb + additionalMb

        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put(VoucherDatabaseHelper.COL_DATA_LIMIT_MB, newLimit)
            if (voucher.status == VoucherStatus.EXPIRED) {
                put(VoucherDatabaseHelper.COL_STATUS, VoucherStatus.ACTIVE.name)
            }
        }
        val rows = db.update(
            VoucherDatabaseHelper.TABLE_VOUCHERS,
            cv,
            "${VoucherDatabaseHelper.COL_CODE} = ?",
            arrayOf(code)
        )
        refreshAll()
        rows > 0
    }

    suspend fun saveProfile(profile: VoucherProfile): Boolean = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val cv = ContentValues().apply {
            put(VoucherDatabaseHelper.COL_PROF_ID, profile.id)
            put(VoucherDatabaseHelper.COL_PROF_NAME, profile.name)
            put(VoucherDatabaseHelper.COL_PROF_TIME_MINS, profile.timeLimitMinutes)
            put(VoucherDatabaseHelper.COL_PROF_DATA_MB, profile.dataLimitMb)
            put(VoucherDatabaseHelper.COL_PROF_DOWN_KBPS, profile.downloadSpeedKbps)
            put(VoucherDatabaseHelper.COL_PROF_UP_KBPS, profile.uploadSpeedKbps)
            put(VoucherDatabaseHelper.COL_PROF_PRICE, profile.priceDisplay)
            put(VoucherDatabaseHelper.COL_PROF_DESC, profile.description)
            put(VoucherDatabaseHelper.COL_PROF_COLOR, profile.badgeColorHex)
        }
        val id = db.insertWithOnConflict(
            VoucherDatabaseHelper.TABLE_PROFILES,
            null,
            cv,
            SQLiteDatabase.CONFLICT_REPLACE
        )
        refreshAll()
        id != -1L
    }

    suspend fun deleteProfile(profileId: String): Boolean = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        val rows = db.delete(
            VoucherDatabaseHelper.TABLE_PROFILES,
            "${VoucherDatabaseHelper.COL_PROF_ID} = ?",
            arrayOf(profileId)
        )
        refreshAll()
        rows > 0
    }
}
