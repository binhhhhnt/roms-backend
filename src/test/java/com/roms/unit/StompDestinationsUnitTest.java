package com.roms.unit;

import com.roms.enums.UserRole;
import com.roms.websocket.StompDestinations;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StompDestinationsUnitTest {

    @Test
    @DisplayName("UTCID01 (TC-F045-01) - Valid role and matching tableId returns true")
    void isAuthorizedToSubscribe_ValidRolesAndTable_ReturnsTrue() {
        assertThat(StompDestinations.isAuthorizedToSubscribe(UserRole.KITCHEN_STAFF, null, StompDestinations.TOPIC_KITCHEN_ORDERS, null)).isTrue();
        assertThat(StompDestinations.isAuthorizedToSubscribe(UserRole.SERVICE_STAFF, null, StompDestinations.TOPIC_TABLES, null)).isTrue();
        assertThat(StompDestinations.isAuthorizedToSubscribe(UserRole.SERVICE_STAFF, null, StompDestinations.TOPIC_BILLS, null)).isTrue();
        assertThat(StompDestinations.isAuthorizedToSubscribe(UserRole.SERVICE_STAFF, null, "/topic/session/10/orders", 5L)).isTrue();
        assertThat(StompDestinations.isAuthorizedToSubscribe(UserRole.TABLE_ACCOUNT, 5L, "/topic/session/10/orders", 5L)).isTrue();
    }

    @Test
    @DisplayName("UTCID02 (TC-F045-02) - TABLE_ACCOUNT wrong table or kitchen/bills returns false")
    void isAuthorizedToSubscribe_TableAccountUnauthorized_ReturnsFalse() {
        assertThat(StompDestinations.isAuthorizedToSubscribe(UserRole.TABLE_ACCOUNT, 5L, "/topic/session/10/orders", 6L)).isFalse();
        assertThat(StompDestinations.isAuthorizedToSubscribe(UserRole.TABLE_ACCOUNT, 5L, StompDestinations.TOPIC_KITCHEN_ORDERS, null)).isFalse();
        assertThat(StompDestinations.isAuthorizedToSubscribe(UserRole.TABLE_ACCOUNT, 5L, StompDestinations.TOPIC_BILLS, null)).isFalse();
    }

    @Test
    @DisplayName("UTCID03 (TC-F045-03) - Null role or null destination returns false")
    void isAuthorizedToSubscribe_NullRoleOrDestination_ReturnsFalse() {
        assertThat(StompDestinations.isAuthorizedToSubscribe(null, 5L, StompDestinations.TOPIC_TABLES, null)).isFalse();
        assertThat(StompDestinations.isAuthorizedToSubscribe(UserRole.SERVICE_STAFF, null, null, null)).isFalse();
    }

    @Test
    @DisplayName("UTCID04 (TC-F045-04) - OWNER on arbitrary destination and /user/... queue return true")
    void isAuthorizedToSubscribe_OwnerAndUserQueue_ReturnsTrue() {
        assertThat(StompDestinations.isAuthorizedToSubscribe(UserRole.OWNER, null, "/unknown", null)).isTrue();
        assertThat(StompDestinations.isAuthorizedToSubscribe(UserRole.TABLE_ACCOUNT, 5L, "/user/queue/notifications", null)).isTrue();
    }
}
