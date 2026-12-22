package com.roms.websocket;

import com.roms.enums.UserRole;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Shared STOMP destination contracts, paths, and subscription authorization rules.
 */
public final class StompDestinations {

    private StompDestinations() {
        // Prevent instantiation
    }

    public static final String WS_ENDPOINT = "/ws";
    public static final String APP_PREFIX = "/app";
    public static final String TOPIC_PREFIX = "/topic";
    public static final String QUEUE_PREFIX = "/queue";
    public static final String USER_PREFIX = "/user";

    // Standard Destinations
    public static final String TOPIC_KITCHEN_ORDERS = "/topic/kitchen/orders";
    public static final String TOPIC_TABLES = "/topic/tables";
    public static final String TOPIC_BILLS = "/topic/bills";
    public static final String TOPIC_SERVICE_READY_DISHES = "/topic/service/ready-dishes";
    public static final String TOPIC_SERVICE_STAFF_CALLS = "/topic/service/staff-calls";
    public static final String TOPIC_SERVICE_STAFF_CALLS_ACK = "/topic/service/staff-calls-ack";
    public static final String TOPIC_STAFF_QR_ORDERS = "/topic/staff/qr-orders";
    public static final String TOPIC_MENU = "/topic/menu";
    public static final String TOPIC_PRINT_JOBS = "/topic/print-jobs";
    public static final String TOPIC_SESSION_ORDERS_PATTERN = "^/topic/session/(\\d+)/orders$";
    public static final String TOPIC_QR_SESSION_PATTERN = "^/topic/qr/session/(\\d+)$";
    public static final String USER_NOTIFICATIONS_QUEUE = "/user/queue/notifications";

    private static final Pattern SESSION_ORDERS_REGEX = Pattern.compile(TOPIC_SESSION_ORDERS_PATTERN);
    private static final Pattern QR_SESSION_REGEX = Pattern.compile(TOPIC_QR_SESSION_PATTERN);

    /**
     * Build destination for kitchen orders topic.
     */
    public static String kitchenOrders() {
        return TOPIC_KITCHEN_ORDERS;
    }

    /**
     * Build destination for service ready dishes alert topic.
     */
    public static String serviceReadyDishes() {
        return TOPIC_SERVICE_READY_DISHES;
    }

    /**
     * Build destination for service staff calls topic.
     */
    public static String serviceStaffCalls() {
        return TOPIC_SERVICE_STAFF_CALLS;
    }

    /**
     * Build destination for service staff calls acknowledgement topic.
     */
    public static String serviceStaffCallsAck() {
        return TOPIC_SERVICE_STAFF_CALLS_ACK;
    }

    /**
     * Build destination for a specific session's order topic.
     *
     * @param sessionId active service session id
     * @return destination string e.g. /topic/session/123/orders
     */
    public static String sessionOrders(Long sessionId) {
        if (sessionId == null) {
            throw new IllegalArgumentException("sessionId must not be null");
        }
        return "/topic/session/" + sessionId + "/orders";
    }

    public static String staffQrOrders() {
        return TOPIC_STAFF_QR_ORDERS;
    }

    public static String qrSession(Long sessionId) {
        if (sessionId == null) {
            throw new IllegalArgumentException("sessionId must not be null");
        }
        return "/topic/qr/session/" + sessionId;
    }

    public static Long extractQrSessionId(String destination) {
        if (destination == null) {
            return null;
        }
        Matcher matcher = QR_SESSION_REGEX.matcher(destination.trim());
        if (matcher.matches()) {
            try {
                return Long.parseLong(matcher.group(1));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * Build destination for tables status topic.
     */
    public static String tables() {
        return TOPIC_TABLES;
    }

    /**
     * Build destination for bills topic.
     */
    public static String bills() {
        return TOPIC_BILLS;
    }

    /**
     * Build destination for menu updates topic.
     */
    public static String menu() {
        return TOPIC_MENU;
    }

    /**
     * Extract sessionId from a session orders topic string, or null if not matching.
     *
     * @param destination STOMP destination string
     * @return sessionId Long or null
     */
    public static Long extractSessionId(String destination) {
        if (destination == null) {
            return null;
        }
        Matcher matcher = SESSION_ORDERS_REGEX.matcher(destination.trim());
        if (matcher.matches()) {
            try {
                return Long.parseLong(matcher.group(1));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * Validate whether a user with the given role and bound tableId is authorized to subscribe to a destination.
     *
     * @param role user's role
     * @param userTableId bound table ID (nullable for staff/owner, present for TABLE_ACCOUNT)
     * @param destination STOMP target destination string
     * @param sessionTableId table ID belonging to the session (required when destination is session-specific)
     * @return true if authorized, false otherwise
     */
    public static boolean isAuthorizedToSubscribe(UserRole role, Long userTableId, String destination, Long sessionTableId) {
        if (role == null || destination == null) {
            return false;
        }

        String dest = destination.trim();

        // OWNER has administrative monitoring access to all topics
        if (role == UserRole.OWNER) {
            return true;
        }

        // Kitchen, service, and cashier staff: kitchen order topics
        if (dest.equals(TOPIC_KITCHEN_ORDERS) || dest.startsWith("/topic/kitchen/")) {
            return role == UserRole.KITCHEN_STAFF
                    || role == UserRole.SERVICE_STAFF
                    || role == UserRole.CASHIER_STAFF;
        }

        // Tables topic: service staff, cashier staff, and table account (tablet)
        if (dest.equals(TOPIC_TABLES) || dest.startsWith("/topic/tables/")) {
            return role == UserRole.SERVICE_STAFF
                    || role == UserRole.CASHIER_STAFF
                    || role == UserRole.TABLE_ACCOUNT;
        }

        // Bills topic: cashier staff or owner (owner handled above)
        if (dest.equals(TOPIC_BILLS) || dest.startsWith("/topic/bills/")) {
            return role == UserRole.CASHIER_STAFF;
        }

        // Service ready dishes & staff QR orders topics: service staff, cashier staff
        if (dest.equals(TOPIC_SERVICE_READY_DISHES)
                || dest.startsWith("/topic/service/")
                || dest.equals(TOPIC_STAFF_QR_ORDERS)
                || dest.startsWith("/topic/staff/")) {
            return role == UserRole.SERVICE_STAFF || role == UserRole.CASHIER_STAFF;
        }

        // Menu updates topic: owner, kitchen staff, service staff, cashier staff, table account
        if (dest.equals(TOPIC_MENU) || dest.startsWith("/topic/menu/")) {
            return role == UserRole.OWNER || role == UserRole.KITCHEN_STAFF
                    || role == UserRole.SERVICE_STAFF || role == UserRole.CASHIER_STAFF
                    || role == UserRole.TABLE_ACCOUNT;
        }

        // Session orders & QR session topics: service staff, cashier staff, or matching table account
        Long parsedSessionId = extractSessionId(dest);
        if (parsedSessionId != null || extractQrSessionId(dest) != null) {
            if (role == UserRole.SERVICE_STAFF || role == UserRole.CASHIER_STAFF) {
                return true;
            }
            if (parsedSessionId != null && role == UserRole.TABLE_ACCOUNT) {
                return userTableId != null && userTableId.equals(sessionTableId);
            }
            return false;
        }

        // User personal notifications queue: any authenticated user
        if (dest.startsWith("/user/") || dest.startsWith("/queue/notifications")) {
            return true;
        }

        return false;
    }
}
