package com.mdmesh.core.command.handlers

import com.mdmesh.core.command.CommandHandler
import com.mdmesh.core.command.CommandResults
import com.mdmesh.core.device.AppInventoryCollector
import com.mdmesh.proto.AppScanRequest
import com.mdmesh.proto.AppScanResult
import com.mdmesh.proto.CommandEnvelope
import com.mdmesh.proto.CommandResult
import com.mdmesh.proto.ProtocolJson

/**
 * `apps.scan` — enumerate installed packages (metadata only) for the console's kiosk app picker.
 * The list is returned as JSON ([AppScanResult]) in the command-result `detail`, so no new endpoint
 * or storage is needed: the console reads it back from command history. Icons come separately via
 * `apps.icons` ([AppIconsHandler]). With `{ "all": true }` ([AppScanRequest]) it lists every package on the device and
 * the HOME state, for support: which package an app's name belongs to, and what Recents may show.
 */
class AppScanHandler(
    private val inventory: AppInventoryCollector,
) : CommandHandler {

    override val type: String = "apps.scan"

    override suspend fun handle(command: CommandEnvelope): CommandResult {
        val req = command.payload?.let {
            runCatching { ProtocolJson.json.decodeFromJsonElement(AppScanRequest.serializer(), it) }
                .getOrElse { e -> return CommandResults.failed(command, "bad payload: ${e.message}") }
        } ?: AppScanRequest()
        val result = runCatching {
            AppScanResult(inventory.scan(req.all), home = if (req.all) inventory.homeState() else null)
        }
            .getOrElse { return CommandResults.failed(command, "scan failed: ${it.message}") }
        val json = ProtocolJson.json.encodeToString(AppScanResult.serializer(), result)
        return CommandResults.done(command, json)
    }
}
