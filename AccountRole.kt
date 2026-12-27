package com.ventrofashions.app.auth

/**
 * Roles are assigned by the trusted backend after authentication.
 * The app must never let a user choose or self-assign an elevated role.
 */
enum class AccountRole {
    CUSTOMER,
    STAFF,
    ADMIN
}

enum class Permission {
    SHOP,
    VIEW_OWN_ORDERS,
    PROCESS_ORDERS,
    RECORD_SALES,
    MANAGE_PRODUCTS,
    MANAGE_STOCK,
    VIEW_REPORTS,
    MANAGE_STAFF,
    MANAGE_CURRENCY
}

fun permissionsFor(role: AccountRole): Set<Permission> = when (role) {
    AccountRole.CUSTOMER -> setOf(Permission.SHOP, Permission.VIEW_OWN_ORDERS)
    AccountRole.STAFF -> setOf(
        Permission.SHOP,
        Permission.PROCESS_ORDERS,
        Permission.RECORD_SALES,
        Permission.MANAGE_STOCK
    )
    AccountRole.ADMIN -> Permission.entries.toSet()
}
