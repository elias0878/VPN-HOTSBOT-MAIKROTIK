package com.agon.app.db

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.agon.app.model.Voucher
import com.agon.app.model.VoucherProfile
import com.agon.app.model.VoucherStatus

class VoucherDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    companion object {
        const val DATABASE_NAME = "mikrotik_portal.db"
        const val DATABASE_VERSION = 1

        const val TABLE_VOUCHERS = "vouchers"
        const val COL_ID = "id"
        const val COL_CODE = "code"
        const val COL_PROFILE_NAME = "profile_name"
        const val COL_TIME_LIMIT_MINS = "time_limit_mins"
        const val COL_DATA_LIMIT_MB = "data_limit_mb"
        const val COL_DOWN_SPEED_KBPS = "down_speed_kbps"
        const val COL_UP_SPEED_KBPS = "up_speed_kbps"
        const val COL_SIMULTANEOUS_DEVICES = "simultaneous_devices"
        const val COL_STATUS = "status"
        const val COL_CREATED_TIME = "created_time"
        const val COL_ACTIVATED_TIME = "activated_time"
        const val COL_EXPIRY_TIME = "expiry_time"
        const val COL_USED_BYTES_DOWN = "used_bytes_down"
        const val COL_USED_BYTES_UP = "used_bytes_up"
        const val COL_USED_TIME_SECS = "used_time_secs"
        const val COL_BOUND_IP = "bound_ip"
        const val COL_BOUND_MAC = "bound_mac"
        const val COL_CUSTOMER_NOTES = "customer_notes"

        const val TABLE_PROFILES = "profiles"
        const val COL_PROF_ID = "id"
        const val COL_PROF_NAME = "name"
        const val COL_PROF_TIME_MINS = "time_limit_mins"
        const val COL_PROF_DATA_MB = "data_limit_mb"
        const val COL_PROF_DOWN_KBPS = "down_kbps"
        const val COL_PROF_UP_KBPS = "up_kbps"
        const val COL_PROF_PRICE = "price_display"
        const val COL_PROF_DESC = "description"
        const val COL_PROF_COLOR = "badge_color"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createVouchersTable = """
            CREATE TABLE $TABLE_VOUCHERS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_CODE TEXT NOT NULL UNIQUE,
                $COL_PROFILE_NAME TEXT NOT NULL,
                $COL_TIME_LIMIT_MINS INTEGER NOT NULL,
                $COL_DATA_LIMIT_MB INTEGER NOT NULL,
                $COL_DOWN_SPEED_KBPS INTEGER NOT NULL,
                $COL_UP_SPEED_KBPS INTEGER NOT NULL,
                $COL_SIMULTANEOUS_DEVICES INTEGER DEFAULT 1,
                $COL_STATUS TEXT NOT NULL,
                $COL_CREATED_TIME INTEGER NOT NULL,
                $COL_ACTIVATED_TIME INTEGER,
                $COL_EXPIRY_TIME INTEGER,
                $COL_USED_BYTES_DOWN INTEGER DEFAULT 0,
                $COL_USED_BYTES_UP INTEGER DEFAULT 0,
                $COL_USED_TIME_SECS INTEGER DEFAULT 0,
                $COL_BOUND_IP TEXT,
                $COL_BOUND_MAC TEXT,
                $COL_CUSTOMER_NOTES TEXT
            )
        """.trimIndent()

        val createProfilesTable = """
            CREATE TABLE $TABLE_PROFILES (
                $COL_PROF_ID TEXT PRIMARY KEY,
                $COL_PROF_NAME TEXT NOT NULL,
                $COL_PROF_TIME_MINS INTEGER NOT NULL,
                $COL_PROF_DATA_MB INTEGER NOT NULL,
                $COL_PROF_DOWN_KBPS INTEGER NOT NULL,
                $COL_PROF_UP_KBPS INTEGER NOT NULL,
                $COL_PROF_PRICE TEXT NOT NULL,
                $COL_PROF_DESC TEXT,
                $COL_PROF_COLOR TEXT NOT NULL
            )
        """.trimIndent()

        db.execSQL(createVouchersTable)
        db.execSQL(createProfilesTable)

        // Seed initial default profiles
        for (profile in VoucherProfile.DEFAULT_PROFILES) {
            val cv = ContentValues().apply {
                put(COL_PROF_ID, profile.id)
                put(COL_PROF_NAME, profile.name)
                put(COL_PROF_TIME_MINS, profile.timeLimitMinutes)
                put(COL_PROF_DATA_MB, profile.dataLimitMb)
                put(COL_PROF_DOWN_KBPS, profile.downloadSpeedKbps)
                put(COL_PROF_UP_KBPS, profile.uploadSpeedKbps)
                put(COL_PROF_PRICE, profile.priceDisplay)
                put(COL_PROF_DESC, profile.description)
                put(COL_PROF_COLOR, profile.badgeColorHex)
            }
            db.insert(TABLE_PROFILES, null, cv)
        }

        // Seed initial ready-to-test vouchers
        val sampleVouchers = listOf(
            Voucher(
                code = "MT-1HR-DEMO",
                profileName = "1 Hour Fast",
                timeLimitMinutes = 60,
                dataLimitMb = 500,
                downloadSpeedKbps = 2048,
                uploadSpeedKbps = 1024,
                status = VoucherStatus.UNUSED,
                customerNotes = "Demo Voucher - Instant test"
            ),
            Voucher(
                code = "MT-3HR-STREAM",
                profileName = "3 Hours Stream",
                timeLimitMinutes = 180,
                dataLimitMb = 1500,
                downloadSpeedKbps = 5120,
                uploadSpeedKbps = 2048,
                status = VoucherStatus.UNUSED,
                customerNotes = "High Speed Stream Pack"
            ),
            Voucher(
                code = "MT-VIP-MAX",
                profileName = "VIP Uncapped",
                timeLimitMinutes = 0,
                dataLimitMb = 0,
                downloadSpeedKbps = 25600,
                uploadSpeedKbps = 10240,
                status = VoucherStatus.UNUSED,
                customerNotes = "VIP Unlimited Speed"
            ),
            Voucher(
                code = "MT-24H-DAILY",
                profileName = "24H Unlimited",
                timeLimitMinutes = 1440,
                dataLimitMb = 5120,
                downloadSpeedKbps = 10240,
                uploadSpeedKbps = 5120,
                status = VoucherStatus.UNUSED,
                customerNotes = "Full Day Voucher"
            ),
            Voucher(
                code = "MT-TRIAL-15M",
                profileName = "15 Min Free Trial",
                timeLimitMinutes = 15,
                dataLimitMb = 100,
                downloadSpeedKbps = 1024,
                uploadSpeedKbps = 512,
                status = VoucherStatus.UNUSED,
                customerNotes = "Welcome Trial"
            )
        )

        for (v in sampleVouchers) {
            val cv = ContentValues().apply {
                put(COL_CODE, v.code)
                put(COL_PROFILE_NAME, v.profileName)
                put(COL_TIME_LIMIT_MINS, v.timeLimitMinutes)
                put(COL_DATA_LIMIT_MB, v.dataLimitMb)
                put(COL_DOWN_SPEED_KBPS, v.downloadSpeedKbps)
                put(COL_UP_SPEED_KBPS, v.uploadSpeedKbps)
                put(COL_SIMULTANEOUS_DEVICES, v.simultaneousDevices)
                put(COL_STATUS, v.status.name)
                put(COL_CREATED_TIME, v.createdTimestamp)
                put(COL_CUSTOMER_NOTES, v.customerNotes)
            }
            db.insert(TABLE_VOUCHERS, null, cv)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_VOUCHERS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PROFILES")
        onCreate(db)
    }

    fun cursorToVoucher(cursor: Cursor): Voucher {
        return Voucher(
            id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
            code = cursor.getString(cursor.getColumnIndexOrThrow(COL_CODE)),
            profileName = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROFILE_NAME)),
            timeLimitMinutes = cursor.getInt(cursor.getColumnIndexOrThrow(COL_TIME_LIMIT_MINS)),
            dataLimitMb = cursor.getLong(cursor.getColumnIndexOrThrow(COL_DATA_LIMIT_MB)),
            downloadSpeedKbps = cursor.getInt(cursor.getColumnIndexOrThrow(COL_DOWN_SPEED_KBPS)),
            uploadSpeedKbps = cursor.getInt(cursor.getColumnIndexOrThrow(COL_UP_SPEED_KBPS)),
            simultaneousDevices = cursor.getInt(cursor.getColumnIndexOrThrow(COL_SIMULTANEOUS_DEVICES)),
            status = try {
                VoucherStatus.valueOf(cursor.getString(cursor.getColumnIndexOrThrow(COL_STATUS)))
            } catch (e: Exception) {
                VoucherStatus.UNUSED
            },
            createdTimestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COL_CREATED_TIME)),
            activatedTimestamp = if (!cursor.isNull(cursor.getColumnIndexOrThrow(COL_ACTIVATED_TIME))) {
                cursor.getLong(cursor.getColumnIndexOrThrow(COL_ACTIVATED_TIME))
            } else null,
            expiryTimestamp = if (!cursor.isNull(cursor.getColumnIndexOrThrow(COL_EXPIRY_TIME))) {
                cursor.getLong(cursor.getColumnIndexOrThrow(COL_EXPIRY_TIME))
            } else null,
            usedBytesDown = cursor.getLong(cursor.getColumnIndexOrThrow(COL_USED_BYTES_DOWN)),
            usedBytesUp = cursor.getLong(cursor.getColumnIndexOrThrow(COL_USED_BYTES_UP)),
            usedTimeSeconds = cursor.getLong(cursor.getColumnIndexOrThrow(COL_USED_TIME_SECS)),
            boundIp = cursor.getString(cursor.getColumnIndexOrThrow(COL_BOUND_IP)),
            boundMac = cursor.getString(cursor.getColumnIndexOrThrow(COL_BOUND_MAC)),
            customerNotes = cursor.getString(cursor.getColumnIndexOrThrow(COL_CUSTOMER_NOTES)) ?: ""
        )
    }

    fun cursorToProfile(cursor: Cursor): VoucherProfile {
        return VoucherProfile(
            id = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROF_ID)),
            name = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROF_NAME)),
            timeLimitMinutes = cursor.getInt(cursor.getColumnIndexOrThrow(COL_PROF_TIME_MINS)),
            dataLimitMb = cursor.getLong(cursor.getColumnIndexOrThrow(COL_PROF_DATA_MB)),
            downloadSpeedKbps = cursor.getInt(cursor.getColumnIndexOrThrow(COL_PROF_DOWN_KBPS)),
            uploadSpeedKbps = cursor.getInt(cursor.getColumnIndexOrThrow(COL_PROF_UP_KBPS)),
            priceDisplay = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROF_PRICE)),
            description = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROF_DESC)) ?: "",
            badgeColorHex = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROF_COLOR)) ?: "#00A3E0"
        )
    }
}
