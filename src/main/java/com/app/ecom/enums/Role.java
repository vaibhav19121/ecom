package com.app.ecom.enums;

/**
 * Account roles. Spring Security sees them as authorities "ROLE_USER" / "ROLE_ADMIN".
 * <ul>
 *   <li>{@link #USER}  – customer: shops, manages own cart/orders/conversations. Every self-registered account.</li>
 *   <li>{@link #ADMIN} – back office: manages catalogue and users. Only granted by another admin or the bootstrap admin.</li>
 * </ul>
 * The stored value stays "USER" (not "CUSTOMER") so existing rows remain valid.
 */
public enum Role {
    USER,
    ADMIN
}
