package com.mdmesh.core.config

import com.mdmesh.core.store.ConfigStateStore
import com.mdmesh.policy.apphiding.AppHidingControl
import com.mdmesh.proto.ConfigApplyPayload
import com.mdmesh.proto.ConfigOutcome

/**
 * Apps hidden from the person (`hiddenApps`), one outcome key each: `hiddenApps.<package>`. Absent = not managed: the
 * apps this section hid are shown again. Only what it hid ([ConfigStateStore.hiddenByConfig]) is ever shown again, so
 * an app hidden by the enrollment QR or by hand stays hidden. An app in the document's kiosk is never hidden.
 */
class HiddenAppsSection(
    private val store: ConfigStateStore,
    private val control: AppHidingControl?,
) : KeyedSection<String>(NAME) {

    /** Never null: an absent section is "not managed", which shows again what this section hid. */
    override fun entries(doc: ConfigApplyPayload): Map<String, String> {
        val section = doc.hiddenApps ?: return emptyMap()
        val kiosk = doc.kiosk?.allowedPackages.orEmpty().toSet() + listOfNotNull(doc.kiosk?.pinPackage)
        return section.packages.filter { it !in kiosk }.associateBy { "$NAME.$it" }
    }

    override fun set(key: String, entry: String): String = toOutcome(control?.hide(entry))

    override fun release(key: String, entry: String?): String? =
        (entry ?: entryOf(key))?.let { pkg -> control?.show(pkg)?.let(::toOutcome) ?: ConfigOutcome.UNSUPPORTED }

    override fun entryOf(key: String): String? = key.removePrefix("$NAME.").takeIf { it.isNotBlank() && it != key }
    override fun packageOf(key: String, entry: String): String = entry
    override fun record(): Map<String, String> = store.hiddenByConfig.associateBy { "$NAME.$it" }
    override fun saveRecord(record: Map<String, String>) { store.hiddenByConfig = record.values.toSet() }

    companion object {
        const val NAME = "hiddenApps"
    }
}
