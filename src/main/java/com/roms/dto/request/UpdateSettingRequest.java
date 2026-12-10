package com.roms.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateSettingRequest {

    @NotNull(message = "menu_price_includes_vat cannot be null")
    @JsonProperty("menu_price_includes_vat")
    @JsonAlias({"menuPriceIncludesVat", "menu_price_includes_vat"})
    private Boolean menuPriceIncludesVat;

    @Size(max = 255, message = "restaurant_name must not exceed 255 characters")
    @JsonProperty("restaurant_name")
    @JsonAlias({"restaurantName", "restaurant_name"})
    private String restaurantName;

    @Size(max = 500, message = "address must not exceed 500 characters")
    @JsonProperty("address")
    private String address;

    @Size(max = 30, message = "phone must not exceed 30 characters")
    @JsonProperty("phone")
    private String phone;

    @Size(max = 500, message = "receipt_footer must not exceed 500 characters")
    @JsonProperty("receipt_footer")
    @JsonAlias({"receiptFooter", "receipt_footer"})
    private String receiptFooter;

    @JsonProperty("print_ready_ticket")
    @JsonAlias({"printReadyTicket", "print_ready_ticket"})
    private Boolean printReadyTicket;

    @JsonProperty("print_kitchen_order_ticket")
    @JsonAlias({"printKitchenOrderTicket", "print_kitchen_order_ticket"})
    private Boolean printKitchenOrderTicket;

    @JsonProperty("qr_ordering_enabled")
    @JsonAlias({"qrOrderingEnabled", "qr_ordering_enabled"})
    private Boolean qrOrderingEnabled;
}
