package com.mdmesh.proto

import org.junit.Assert.assertEquals
import org.junit.Test

class AppInventoryTest {

    @Test
    fun `scan result round-trips`() {
        val r = AppScanResult(
            apps = listOf(
                AppInfo("com.android.settings", "Settings", system = true, launchable = true, versionName = "14", versionCode = 34),
                AppInfo("com.example.app", "Example"),
            ),
        )
        val json = ProtocolJson.json.encodeToString(AppScanResult.serializer(), r)
        assertEquals(r, ProtocolJson.json.decodeFromString(AppScanResult.serializer(), json))
    }

    @Test
    fun `a full scan carries enabled, installed and the home state, a plain one leaves them out`() {
        val full = AppScanResult(
            apps = listOf(
                AppInfo("com.samsung.android.svc", "Samsung Services", system = true, enabled = true, installed = true),
            ),
            home = HomeState(
                "com.mdmesh.agent/com.mdmesh.agent.OnePageHomeActivity",
                listOf(AgentTask(7, "a.B", "a.B", 1, "10000000")),
                listOf("1797500000000", "com.mdmesh.agent.StatusActivity:0"),
            ),
        )
        val json = ProtocolJson.json.encodeToString(AppScanResult.serializer(), full)
        assertEquals(full, ProtocolJson.json.decodeFromString(AppScanResult.serializer(), json))
        val plain =
            ProtocolJson.json.encodeToString(AppScanResult.serializer(), AppScanResult(listOf(AppInfo("a.b", "A"))))
        assertEquals(false, plain.contains("enabled") || plain.contains("installed") || plain.contains("home"))
    }

    @Test
    fun `scan request defaults to the launchable apps and reads all`() {
        assertEquals(AppScanRequest(), ProtocolJson.json.decodeFromString(AppScanRequest.serializer(), "{}"))
        val all = ProtocolJson.json.decodeFromString(AppScanRequest.serializer(), "{\"all\":true}")
        assertEquals(AppScanRequest(all = true), all)
        assertEquals(true, DeviceAction.ADVERTISED_KEYS.contains(DeviceAction.APPS_SCAN_ALL_KEY))
    }

    @Test
    fun `icons request and result round-trip`() {
        val req = AppIconsRequest(listOf("com.a", "com.b"))
        assertEquals(
            req,
            ProtocolJson.json.decodeFromString(
                AppIconsRequest.serializer(),
                ProtocolJson.json.encodeToString(AppIconsRequest.serializer(), req),
            ),
        )
        val res = AppIconsResult(listOf(AppIcon("com.a", "QUJD")))
        assertEquals(
            res,
            ProtocolJson.json.decodeFromString(
                AppIconsResult.serializer(),
                ProtocolJson.json.encodeToString(AppIconsResult.serializer(), res),
            ),
        )
    }
}
