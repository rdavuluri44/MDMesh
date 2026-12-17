package com.mdmesh.core.config

import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.organisation.OrganisationControl
import com.mdmesh.proto.ConfigApplyPayload
import com.mdmesh.proto.ConfigOrganisation

/**
 * The organisation's name (`organisation`), which Android puts in its own managed-device sentences. Absent = not
 * managed: a name an earlier document set is cleared.
 */
class OrganisationSection(private val control: OrganisationControl?) : ValueSection<ConfigOrganisation>(NAME) {
    override fun desired(doc: ConfigApplyPayload): ConfigOrganisation? = doc.organisation

    override fun set(value: ConfigOrganisation): PolicyOutcome = control?.set(value.name) ?: PolicyOutcome.Unsupported

    override fun release(): PolicyOutcome? = control?.clear()

    companion object {
        const val NAME = "organisation"
    }
}
