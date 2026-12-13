package com.example.midi

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import com.example.model.MidiDeviceSummary
import com.example.model.MidiEventType
import com.example.model.MidiHexEvent
import com.example.model.MidiNoteFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Live Android USB-C + Bluetooth BLE MIDI hub with seamless Virtual Studio fallback.
 *
 * Automatically recognizes M-VAVE FM-1, Dirtywave M8 Tracker, and M-VAVE SMK-37 hardware
 * endpoints, opens live input/output ports, transmits Note/CC/Clock/DX7 SysEx payloads,
 * and streams timestamped hex telemetry to the Hex Event Monitor.
 */
class AndroidMidiHub(private val context: Context) {

    companion object {
        // Standard Bluetooth LE MIDI Service UUID
        private val BLE_MIDI_SERVICE_UUID: UUID =
            UUID.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700")
        private const val MAX_LOG_SIZE = 120
    }

    interface IncomingMidiListener {
        fun onIncomingNoteOn(sourceGear: String, channel: Int, note: Int, velocity: Int)
        fun onIncomingNoteOff(sourceGear: String, channel: Int, note: Int)
        fun onIncomingCc(sourceGear: String, channel: Int, cc: Int, value: Int)
    }

    private val midiManager: MidiManager? =
        context.getSystemService(Context.MIDI_SERVICE) as? MidiManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val eventIdGen = AtomicLong(1L)

    private val openDevices = ConcurrentHashMap<String, MidiDevice>()
    private val inputPorts = ConcurrentHashMap<String, MidiInputPort>() // We SEND to device's input port
    private val outputPorts = ConcurrentHashMap<String, MidiOutputPort>() // We RECEIVE from device's output port
    private val bleDiscovered = ConcurrentHashMap<String, BluetoothDevice>()

    private var listener: IncomingMidiListener? = null
    private var bleScanCallback: ScanCallback? = null

    private val _devices = MutableStateFlow<List<MidiDeviceSummary>>(virtualBaselineDevices())
    val devices: StateFlow<List<MidiDeviceSummary>> = _devices.asStateFlow()

    private val _hexEvents = MutableStateFlow<List<MidiHexEvent>>(emptyList())
    val hexEvents: StateFlow<List<MidiHexEvent>> = _hexEvents.asStateFlow()

    private val _isScanningBle = MutableStateFlow(false)
    val isScanningBle: StateFlow<Boolean> = _isScanningBle.asStateFlow()

    private val _hardwareConnectedCount = MutableStateFlow(0)
    val hardwareConnectedCount: StateFlow<Int> = _hardwareConnectedCount.asStateFlow()

    private val deviceCallback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            refreshUsbDevices()
            openUsbDevice(device)
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            val key = "usb_${device.id}"
            closeEndpoint(key)
            refreshUsbDevices()
        }
    }

    fun start(incomingListener: IncomingMidiListener) {
        listener = incomingListener
        try {
            midiManager?.registerDeviceCallback(deviceCallback, mainHandler)
            refreshUsbDevices()
            queryMidiDevices().forEach { openUsbDevice(it) }
        } catch (_: Throwable) {
            // Safe fallback on devices/emulators without MIDI service
        }
    }

    fun stop() {
        stopBleScan()
        try {
            midiManager?.unregisterDeviceCallback(deviceCallback)
        } catch (_: Throwable) {
        }
        openDevices.keys.toList().forEach { closeEndpoint(it) }
        listener = null
    }

    fun hasBlePermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun scanUsbAndBle() {
        refreshUsbDevices()
        queryMidiDevices().forEach { openUsbDevice(it) }
        if (!hasBlePermissions()) {
            logEvent("SYS", "HUB", MidiEventType.SYSEX, "--", "USB refreshed · Grant BLE permission for wireless FM-1/SMK-37")
            return
        }
        val btMgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val scanner = btMgr?.adapter?.bluetoothLeScanner
        if (scanner == null || btMgr.adapter?.isEnabled != true) {
            logEvent("SYS", "HUB", MidiEventType.SYSEX, "--", "USB refreshed · Bluetooth adapter off")
            return
        }

        stopBleScan()
        _isScanningBle.value = true
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val dev = result.device ?: return
                val addr = dev.address ?: return
                if (!bleDiscovered.containsKey(addr)) {
                    bleDiscovered[addr] = dev
                    openBleDevice(dev)
                    refreshUsbDevices()
                }
            }
        }
        bleScanCallback = callback
        try {
            val filter = ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(BLE_MIDI_SERVICE_UUID))
                .build()
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            scanner.startScan(listOf(filter), settings, callback)
            logEvent("BLE", "HUB", MidiEventType.SYSEX, "--", "Scanning BLE MIDI (FM-1 / SMK-37)...")
            mainHandler.postDelayed({ stopBleScan() }, 6500L)
        } catch (_: Throwable) {
            _isScanningBle.value = false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopBleScan() {
        val cb = bleScanCallback ?: return
        bleScanCallback = null
        _isScanningBle.value = false
        try {
            val btMgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            btMgr?.adapter?.bluetoothLeScanner?.stopScan(cb)
        } catch (_: Throwable) {
        }
    }

    fun sendNoteOn(source: String, targetGear: String, channel: Int, note: Int, velocity: Int) {
        val ch = (channel - 1).coerceIn(0, 15)
        val status = (0x90 or ch).toByte()
        val data = byteArrayOf(status, (note and 0x7F).toByte(), (velocity and 0x7F).toByte())
        dispatchToHardware(targetGear, data)
        logEvent(
            source = source,
            dest = targetGear,
            type = MidiEventType.NOTE,
            hexBytes = formatHex(data),
            summary = "ON ${MidiNoteFormatter.format(note)} v${MidiNoteFormatter.hex2(velocity)} CH${channel}"
        )
    }

    fun sendNoteOff(source: String, targetGear: String, channel: Int, note: Int) {
        val ch = (channel - 1).coerceIn(0, 15)
        val status = (0x80 or ch).toByte()
        val data = byteArrayOf(status, (note and 0x7F).toByte(), 0x00)
        dispatchToHardware(targetGear, data)
        logEvent(
            source = source,
            dest = targetGear,
            type = MidiEventType.NOTE,
            hexBytes = formatHex(data),
            summary = "OFF ${MidiNoteFormatter.format(note)} CH${channel}"
        )
    }

    fun sendCc(source: String, targetGear: String, channel: Int, cc: Int, value: Int) {
        val ch = (channel - 1).coerceIn(0, 15)
        val status = (0xB0 or ch).toByte()
        val data = byteArrayOf(status, (cc and 0x7F).toByte(), (value and 0x7F).toByte())
        dispatchToHardware(targetGear, data)
        logEvent(
            source = source,
            dest = targetGear,
            type = MidiEventType.CC,
            hexBytes = formatHex(data),
            summary = "CC${cc} = ${value} (0x${MidiNoteFormatter.hex2(value)}) CH${channel}"
        )
    }

    fun sendPitchBend(source: String, targetGear: String, channel: Int, normalizedMinusOneToOne: Float) {
        val ch = (channel - 1).coerceIn(0, 15)
        val bend14 = ((normalizedMinusOneToOne.coerceIn(-1f, 1f) + 1f) * 8191.5f).toInt().coerceIn(0, 16383)
        val lsb = (bend14 and 0x7F).toByte()
        val msb = ((bend14 shr 7) and 0x7F).toByte()
        val data = byteArrayOf((0xE0 or ch).toByte(), lsb, msb)
        dispatchToHardware(targetGear, data)
        logEvent(
            source = source,
            dest = targetGear,
            type = MidiEventType.CC,
            hexBytes = formatHex(data),
            summary = "PITCH ${String.format("%+.2f", normalizedMinusOneToOne)} CH${channel}"
        )
    }

    fun sendSysEx(source: String, targetGear: String, bytes: ByteArray, summary: String) {
        dispatchToHardware(targetGear, bytes)
        val preview = bytes.take(8).joinToString(" ") { String.format("%02X", it.toInt() and 0xFF) } +
            if (bytes.size > 8) " … F7" else ""
        logEvent(
            source = source,
            dest = targetGear,
            type = MidiEventType.SYSEX,
            hexBytes = preview,
            summary = "$summary (${bytes.size}B)"
        )
    }

    fun sendClockRealtime(byteVal: Int, label: String) {
        val data = byteArrayOf(byteVal.toByte())
        dispatchToHardware("ALL", data)
        logEvent(
            source = "M8 SEQ",
            dest = "ALL",
            type = MidiEventType.CLOCK,
            hexBytes = String.format("%02X", byteVal and 0xFF),
            summary = label
        )
    }

    fun sendAllNotesOff() {
        for (ch in 1..16) {
            val data = byteArrayOf((0xB0 or (ch - 1)).toByte(), 123, 0)
            dispatchToHardware("ALL", data)
        }
        logEvent("HUB", "ALL", MidiEventType.CC, "B0 7B 00", "PANIC: All Notes Off (CH 1-16)")
    }

    fun clearLog() {
        _hexEvents.value = emptyList()
    }

    private fun dispatchToHardware(targetGear: String, bytes: ByteArray) {
        if (inputPorts.isEmpty()) return
        for ((key, port) in inputPorts) {
            val matches = targetGear == "ALL" || key.contains(targetGear, ignoreCase = true) ||
                targetGear == "FM-1" || targetGear == "M8"
            if (matches) {
                try {
                    port.send(bytes, 0, bytes.size)
                } catch (_: Throwable) {
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun queryMidiDevices(): Array<MidiDeviceInfo> {
        val mgr = midiManager ?: return emptyArray()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            mgr.getDevicesForTransport(MidiManager.TRANSPORT_MIDI_BYTE_STREAM).toTypedArray()
        } else {
            mgr.devices
        }
    }

    private fun openUsbDevice(info: MidiDeviceInfo) {
        val mgr = midiManager ?: return
        val name = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "USB MIDI #${info.id}"
        val matchedGear = matchGearName(name)
        val key = "usb_${info.id}_$matchedGear"
        if (openDevices.containsKey(key)) return

        mgr.openDevice(info, { device ->
            if (device != null) {
                openDevices[key] = device
                attachPorts(key, matchedGear, device, info)
                refreshUsbDevices()
                logEvent("USB", "HUB", MidiEventType.SYSEX, "--", "Connected $name ($matchedGear)")
            }
        }, mainHandler)
    }

    @SuppressLint("MissingPermission")
    private fun openBleDevice(btDevice: BluetoothDevice) {
        val mgr = midiManager ?: return
        val name = btDevice.name ?: btDevice.address ?: "BLE MIDI"
        val matchedGear = matchGearName(name)
        val key = "ble_${btDevice.address}_$matchedGear"
        if (openDevices.containsKey(key)) return

        mgr.openBluetoothDevice(btDevice, { device ->
            if (device != null) {
                openDevices[key] = device
                attachPorts(key, matchedGear, device, device.info)
                refreshUsbDevices()
                logEvent("BLE", "HUB", MidiEventType.SYSEX, "--", "Connected BLE $name ($matchedGear)")
            }
        }, mainHandler)
    }

    private fun attachPorts(key: String, gear: String, device: MidiDevice, info: MidiDeviceInfo) {
        if (info.inputPortCount > 0) {
            device.openInputPort(0)?.let { inputPorts[key] = it }
        }
        if (info.outputPortCount > 0) {
            device.openOutputPort(0)?.let { outPort ->
                outputPorts[key] = outPort
                outPort.connect(object : MidiReceiver() {
                    override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
                        parseIncoming(gear, msg, offset, count)
                    }
                })
            }
        }
    }

    private fun parseIncoming(gear: String, msg: ByteArray, offset: Int, count: Int) {
        if (count <= 0 || offset + count > msg.size) return
        val status = msg[offset].toInt() and 0xFF
        val typeNibble = status and 0xF0
        val ch = (status and 0x0F) + 1
        val d1 = if (count > 1) msg[offset + 1].toInt() and 0x7F else 0
        val d2 = if (count > 2) msg[offset + 2].toInt() and 0x7F else 0
        val slice = msg.copyOfRange(offset, (offset + count).coerceAtMost(offset + 8))

        when (typeNibble) {
            0x90 -> {
                if (d2 > 0) {
                    listener?.onIncomingNoteOn(gear, ch, d1, d2)
                    logEvent(gear, "HUB", MidiEventType.NOTE, formatHex(slice), "RX ON ${MidiNoteFormatter.format(d1)} v${MidiNoteFormatter.hex2(d2)} CH$ch")
                } else {
                    listener?.onIncomingNoteOff(gear, ch, d1)
                    logEvent(gear, "HUB", MidiEventType.NOTE, formatHex(slice), "RX OFF ${MidiNoteFormatter.format(d1)} CH$ch")
                }
            }
            0x80 -> {
                listener?.onIncomingNoteOff(gear, ch, d1)
                logEvent(gear, "HUB", MidiEventType.NOTE, formatHex(slice), "RX OFF ${MidiNoteFormatter.format(d1)} CH$ch")
            }
            0xB0 -> {
                listener?.onIncomingCc(gear, ch, d1, d2)
                logEvent(gear, "HUB", MidiEventType.CC, formatHex(slice), "RX CC$d1 = $d2 CH$ch")
            }
            else -> {
                if (status != 0xF8) { // Avoid flooding log with 24ppqn clock ticks
                    logEvent(gear, "HUB", MidiEventType.SYSEX, formatHex(slice), "RX MIDI 0x${MidiNoteFormatter.hex2(status)}")
                }
            }
        }
    }

    private fun closeEndpoint(key: String) {
        try { inputPorts.remove(key)?.close() } catch (_: Throwable) {}
        try { outputPorts.remove(key)?.close() } catch (_: Throwable) {}
        try { openDevices.remove(key)?.close() } catch (_: Throwable) {}
    }

    @SuppressLint("MissingPermission")
    private fun refreshUsbDevices() {
        val hwList = mutableListOf<MidiDeviceSummary>()
        queryMidiDevices().forEach { info ->
            val name = info.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: "USB MIDI #${info.id}"
            val gear = matchGearName(name)
            val transport = if (info.type == MidiDeviceInfo.TYPE_BLUETOOTH) "BLE" else "USB-C"
            hwList += MidiDeviceSummary(
                id = "hw_${info.id}",
                name = name,
                transport = transport,
                hasInput = info.outputPortCount > 0,
                hasOutput = info.inputPortCount > 0,
                connected = true,
                matchedGear = gear
            )
        }
        _hardwareConnectedCount.value = hwList.size
        _devices.value = hwList + virtualBaselineDevices()
    }

    private fun matchGearName(raw: String): String {
        val lower = raw.lowercase(Locale.US)
        return when {
            lower.contains("fm-1") || lower.contains("fm1") || lower.contains("cuvave") -> "FM-1"
            lower.contains("m8") || lower.contains("dirtywave") || lower.contains("teensy") -> "M8"
            lower.contains("smk") || lower.contains("37") || lower.contains("m-vave") -> "SMK-37"
            else -> "GENERIC"
        }
    }

    private fun virtualBaselineDevices(): List<MidiDeviceSummary> = listOf(
        MidiDeviceSummary("virt_fm1", "M-VAVE FM-1 (Internal DSP)", "VIRTUAL", hasInput = false, hasOutput = true, connected = true, matchedGear = "FM-1"),
        MidiDeviceSummary("virt_m8", "Dirtywave M8 (Internal Seq)", "VIRTUAL", hasInput = true, hasOutput = true, connected = true, matchedGear = "M8"),
        MidiDeviceSummary("virt_smk", "M-VAVE SMK-37 (Touch Deck)", "VIRTUAL", hasInput = true, hasOutput = false, connected = true, matchedGear = "SMK-37")
    )

    private fun formatHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { String.format("%02X", it.toInt() and 0xFF) }

    private fun logEvent(
        source: String,
        dest: String,
        type: MidiEventType,
        hexBytes: String,
        summary: String
    ) {
        val entry = MidiHexEvent(
            id = eventIdGen.getAndIncrement(),
            timestamp = timeFormat.format(Date()),
            source = source,
            dest = dest,
            type = type,
            hexBytes = hexBytes,
            summary = summary
        )
        val current = _hexEvents.value
        val next = (listOf(entry) + current).take(MAX_LOG_SIZE)
        _hexEvents.value = next
    }
}
