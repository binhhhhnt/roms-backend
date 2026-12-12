package com.roms.service;

import com.roms.dto.request.ProformaPrintRequest;
import java.util.List;

public interface PrinterService {

    /**
     * Enumerates all printer devices installed on the host operating system.
     */
    List<String> getInstalledPrinters();

    /**
     * Prints an official payment receipt for a completed bill using the configured bill printer.
     */
    void printBill(Long billId);

    default void printBill(Long billId, String printerName, String paperSize) {
        printBill(billId);
    }

    default void printBill(Long billId, String agentId, String printerName, String paperSize) {
        printBill(billId, printerName, paperSize);
    }

    /**
     * Prints a proforma receipt (phiếu tạm tính) for an active dining session.
     */
    void printProforma(Long sessionId);

    default void printProforma(Long sessionId, ProformaPrintRequest request) {
        printProforma(sessionId);
    }

    /**
     * Prints a kitchen ready ticket when items in an order are ready for pickup.
     *
     * @param orderId ID of the parent order
     * @param readyOrderItemIds IDs of items marked READY
     */
    void printKitchenReadyTicket(Long orderId, List<Long> readyOrderItemIds);

    default void printKitchenReadyTicket(Long orderId, List<Long> readyOrderItemIds, String printerName, String paperSize) {
        printKitchenReadyTicket(orderId, readyOrderItemIds);
    }

    default void printKitchenReadyTicket(Long orderId, List<Long> readyOrderItemIds, String agentId, String printerName, String paperSize) {
        printKitchenReadyTicket(orderId, readyOrderItemIds, printerName, paperSize);
    }

    void printKitchenOrderTicket(Long orderId, List<Long> orderItemIds);

    default void printKitchenOrderTicket(Long orderId, List<Long> orderItemIds, String printerName, String paperSize) {
        printKitchenOrderTicket(orderId, orderItemIds);
    }

    default void printKitchenOrderTicket(Long orderId, List<Long> orderItemIds, String agentId, String printerName, String paperSize) {
        printKitchenOrderTicket(orderId, orderItemIds, printerName, paperSize);
    }
}

