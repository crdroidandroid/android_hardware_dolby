/*
 * Copyright (C) 2025-2026 AxionOS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lunaris.dolby.audio

import android.os.HwBinder
import android.os.HwParcel
import android.os.IBinder
import android.os.Parcel
import android.os.ServiceManager
import org.lunaris.dolby.DolbyConstants

/**
 * Client for the vendor Dolby Management Service (DMS).
 *
 * This is the channel for the DAX parameters the AudioEffect path cannot carry. The parameter
 * *names* DolbyHalBridge used to write through AudioManager.setParameters() only ever meant
 * something to DMS: libdlbdsservice.so is where the name table lives, no audio HAL property
 * consumer knows them, so every one of those calls was silently dropped. DMS also has to be
 * the other end, because it is the master service that pushes tuning to the effect.
 *
 * Two generations of the service exist, and a device has one of them:
 *
 *  - [AidlDms]: vendor.dolby.dms.IDms/default (DAX3 3.13, stock vendor of the device)
 *  - [HidlDms]: vendor.dolby.hardware.dms@2.0::IDms/default (DAX3 3.7, hardware/dolby/hidl)
 *
 * Neither comes with an interface file, so there are no generated Java stubs and the binder is
 * driven directly. Every constant here was read out of the vendor's own generated proxies.
 *
 * The app runs as system_app (sharedUserId=android.uid.system). The policy and the framework
 * matrix entry for it are in the sepolicy directory and dolby_framework_matrix.xml of
 * hardware/dolby/aidl and hardware/dolby/hidl.
 */
object DolbyDmsBridge {

    private const val TAG = "DolbyDmsBridge"

    /**
     * DAX parameters (dolby::Parameter), named as in the tuning file dax-default.xml. The
     * numbers come from the name table in libdlbdsservice.so and are not the same in both
     * engine versions: 3.13 has additional parameters in between.
     */
    enum class Param(val hidlId: Int, val aidlId: Int) {
        BASS_ENHANCER_BOOST(9, 10),
        BASS_ENHANCER_CUTOFF_FREQUENCY(10, 11),
        BASS_ENHANCER_ENABLE(11, 12),
        BASS_ENHANCER_WIDTH(12, 13),
        CALIBRATION_BOOST(17, 18),
        HEADPHONE_VIRTUALIZER_MODE(30, 31),
        HEADPHONE_VIRTUALIZER_STEERER_SOURCE_DISTANCE(31, 32),
        SPEAKER_VIRTUALIZER_MODE(69, 71),
        VIRTUAL_BASS_BLEND_LINEAR_GAIN(72, 75),
        VIRTUAL_BASS_PROCESS_ENABLE(74, 77),
        VIRTUAL_BASS_MODE(80, 83),
        VIRTUAL_BASS_OVERALL_GAIN(81, 84),
        VIRTUAL_BASS_ROLLOFF_GAIN(82, 85),
        VIRTUAL_BASS_SLOPE_GAIN(83, 86),
        VIRTUALIZER_ENABLE(88, 91),
        VIRTUALIZER_START_BAND(91, 96),
    }

    /** One generation of the service. Both calls throw when the transaction fails. */
    private interface Dms {
        fun set(param: Param, value: Int)
        fun get(param: Param): Int
    }

    /**
     * vendor.dolby.dms.IDms. It has no call per parameter, only
     * `oneway sendCommand(int id, in byte[] data)` and
     * `byte[] handleRequest(int id, in byte[] data)`. The byte arrays are flattened parcels:
     * SINT takes a vector of int32 ids and a vector of int64 values, GINT takes the ids and
     * returns the values. A vector is an int32 count and then the elements without padding.
     */
    private class AidlDms(private val binder: IBinder) : Dms {

        override fun set(param: Param, value: Int) {
            val payload = flatten {
                writeInt(1)
                writeInt(param.aidlId)
                writeInt(1)
                writeLong(value.toLong())
            }
            val data = Parcel.obtain()
            try {
                data.writeInterfaceToken(IFACE)
                data.writeInt(COMMAND_SET_INT_PARAMS)
                data.writeByteArray(payload)
                // One way: the engine does not report a rejected parameter here
                check(binder.transact(CODE_SEND_COMMAND, data, null, IBinder.FLAG_ONEWAY)) {
                    "unknown transaction"
                }
            } finally {
                data.recycle()
            }
        }

        override fun get(param: Param): Int {
            val payload = flatten {
                writeInt(1)
                writeInt(param.aidlId)
            }
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            val values = Parcel.obtain()
            try {
                data.writeInterfaceToken(IFACE)
                data.writeInt(COMMAND_GET_INT_PARAMS)
                data.writeByteArray(payload)
                check(binder.transact(CODE_HANDLE_REQUEST, data, reply, 0)) {
                    "unknown transaction"
                }
                reply.readException()
                val bytes = checkNotNull(reply.createByteArray()) { "no data" }
                values.unmarshall(bytes, 0, bytes.size)
                values.setDataPosition(0)
                check(values.readInt() == 1) { "no value" }
                return values.readLong().toInt()
            } finally {
                values.recycle()
                reply.recycle()
                data.recycle()
            }
        }

        private inline fun flatten(write: Parcel.() -> Unit): ByteArray {
            val parcel = Parcel.obtain()
            return try {
                parcel.write()
                parcel.marshall()
            } finally {
                parcel.recycle()
            }
        }

        companion object {
            const val IFACE = "vendor.dolby.dms.IDms"

            private const val CODE_SEND_COMMAND = IBinder.FIRST_CALL_TRANSACTION
            private const val CODE_HANDLE_REQUEST = IBinder.FIRST_CALL_TRANSACTION + 1

            private const val COMMAND_SET_INT_PARAMS = 0x53494E54 // SINT
            private const val COMMAND_GET_INT_PARAMS = 0x47494E54 // GINT
        }
    }

    /**
     * vendor.dolby.hardware.dms@2.0::IDms. The wire sequence of setIntParam() is
     * writeInterfaceToken(), writeUint32(paramId), writeInt64(value), and the reply starts
     * with a hidl Status. HwParcel lands on the same native functions as the proxy, so the
     * parcels are identical. The scalar calls need no hidl_vec.
     */
    private class HidlDms : Dms {

        override fun set(param: Param, value: Int) =
            transact(CODE_SET_INT_PARAM, param, { writeInt64(value.toLong()) }, { })

        override fun get(param: Param): Int =
            transact(CODE_GET_INT_PARAM, param, { }, { readInt64().toInt() })

        private inline fun <T> transact(
            code: Int,
            param: Param,
            write: HwParcel.() -> Unit,
            read: HwParcel.() -> T
        ): T {
            // Throws NoSuchElementException when the service is not there
            val binder = HwBinder.getService(IFACE, INSTANCE)
            val request = HwParcel()
            val reply = HwParcel()
            try {
                request.writeInterfaceToken(IFACE)
                request.writeInt32(param.hidlId)
                request.write()
                binder.transact(code, request, reply, 0)
                reply.verifySuccess()
                return reply.read()
            } finally {
                request.releaseTemporaryStorage()
                reply.release()
            }
        }

        companion object {
            private const val IFACE = "vendor.dolby.hardware.dms@2.0::IDms"
            private const val INSTANCE = "default"

            // BpHwDms transaction codes, in .hal declaration order.
            private const val CODE_GET_INT_PARAM = 20
            private const val CODE_SET_INT_PARAM = 21
        }
    }

    /** Set once a transaction has succeeded; stays false when the service is not running. */
    @Volatile
    var isAvailable: Boolean = false
        private set

    /** Looked up for each call, so a restarted service is found again. */
    private fun dms(): Dms =
        ServiceManager.checkService("${AidlDms.IFACE}/default")?.let { AidlDms(it) } ?: HidlDms()

    /**
     * Sets one parameter. True means that the service took the call; the AIDL service does not
     * tell whether the engine accepted the value.
     */
    fun setIntParam(param: Param, value: Int): Boolean = try {
        dms().set(param, value)
        isAvailable = true
        true
    } catch (t: Throwable) {
        DolbyConstants.dlog(TAG, "setIntParam($param, $value) failed: $t")
        false
    }

    /**
     * Sets a batch of parameters, in iteration order of [values]. Returns how many went
     * through, so callers can tell a missing service (0) from a rejected parameter.
     */
    fun setIntParams(values: Map<Param, Int>): Int =
        values.entries.count { (param, value) -> setIntParam(param, value) }

    /**
     * Reads a value back out of the engine; this is how to confirm on device that a parameter
     * id means what the table above claims.
     */
    fun getIntParam(param: Param): Int? = try {
        dms().get(param).also { isAvailable = true }
    } catch (t: Throwable) {
        DolbyConstants.dlog(TAG, "getIntParam($param) failed: $t")
        null
    }
}
