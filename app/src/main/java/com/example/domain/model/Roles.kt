package com.example.domain.model

/**
 * Authoritative role mapping matching `src/utils/roles.ts`.
 * Unknown or unrecognized roles collapse strictly to read-only USER.
 */
enum class UserRole(
    val wireName: String,
    val label: String,
    val description: String,
) {
    ADMIN("admin", "Finance Admin", "Full access, including users, roles, locks, backup and restore."),
    ACCOUNTANT("accountant", "Accountant", "Can enter, edit and void plain entries. No backup, restore, users or locks."),
    GENERAL_MANAGER("general_manager", "General Manager", "Read-only."),
    CEO("ceo", "CEO", "Read-only."),
    CTO("cto", "CTO", "Read-only."),
    VISITOR("visitor", "Visitor", "Read-only."),
    USER("user", "User", "Read-only.");

    val canEdit: Boolean
        get() = this == ADMIN || this == ACCOUNTANT

    val isAdmin: Boolean
        get() = this == ADMIN

    val canViewAudit: Boolean
        get() = this == ADMIN

    val canVoidLinkedEntries: Boolean
        get() = this == ADMIN

    val canVerifyOrRestore: Boolean
        get() = this == ADMIN

    companion object {
        fun fromWire(value: String?): UserRole =
            entries.firstOrNull { it.wireName == value } ?: USER
    }
}
