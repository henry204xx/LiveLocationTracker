package com.if3210.nimons360.ui.familydetail

import android.os.Bundle
import androidx.core.os.bundleOf

const val ARG_FAMILY_ID = "family_id"
const val ARG_ENTRY_SOURCE = "entry_source"
const val ARG_OPEN_JOIN_ON_ENTER = "open_join_on_enter"

const val FAMILY_DETAIL_RESULT_KEY = "family_detail_result"
const val FAMILY_DETAIL_RESULT_FAMILY_ID = "family_detail_result_family_id"
const val FAMILY_DETAIL_RESULT_MEMBERSHIP_CHANGED = "family_detail_result_membership_changed"

enum class FamilyDetailEntrySource {
    HOME_MY_FAMILY,
    HOME_DISCOVER_ROW,
    HOME_DISCOVER_JOIN,
    FAMILIES_LIST,
    CREATE_FAMILY,
    ;

    companion object {
        fun fromRawValue(value: String?): FamilyDetailEntrySource {
            return entries.firstOrNull { it.name == value } ?: FAMILIES_LIST
        }
    }
}

internal fun familyDetailArguments(
    familyId: Int,
    source: FamilyDetailEntrySource,
    openJoinOnEnter: Boolean,
): Bundle {
    return bundleOf(
        ARG_FAMILY_ID to familyId,
        ARG_ENTRY_SOURCE to source.name,
        ARG_OPEN_JOIN_ON_ENTER to openJoinOnEnter,
    )
}
