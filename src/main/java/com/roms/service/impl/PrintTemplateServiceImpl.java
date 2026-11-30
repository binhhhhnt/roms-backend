package com.roms.service.impl;

import com.roms.dto.event.PrintJobEvent;
import com.roms.dto.response.RestaurantSettingResponse;
import com.roms.service.PrintTemplateService;
import com.roms.service.RestaurantSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
@RequiredArgsConstructor
public class PrintTemplateServiceImpl implements PrintTemplateService {

    private final RestaurantSettingService settingService;

    @Override
    public String renderPreviewHtml(PrintJobEvent.JobType type, String paperSizeOverride) {
        RestaurantSettingResponse settings = settingService.getSettings();
        PrintJobEvent.JobType jobType = type != null ? type : PrintJobEvent.JobType.BILL;
        String paperSize = resolvePaperSize(jobType, paperSizeOverride, settings);

        if (jobType == PrintJobEvent.JobType.KITCHEN_READY || jobType == PrintJobEvent.JobType.KITCHEN_ORDER) {
            return buildKitchenTicketPreviewHtml(jobType, paperSize);
        }
        return buildReceiptPreviewHtml(jobType, paperSize, settings);
    }

    private String resolvePaperSize(PrintJobEvent.JobType type, String override, RestaurantSettingResponse settings) {
        if (override != null && !override.isBlank() && !"DEFAULT".equalsIgnoreCase(override)) {
            return override.trim().toUpperCase();
        }
        if (type == PrintJobEvent.JobType.BILL || type == PrintJobEvent.JobType.PROFORMA) {
            return settings.getBillPaperSize() != null ? settings.getBillPaperSize() : "K80";
        }
        return settings.getReadyTicketPaperSize() != null ? settings.getReadyTicketPaperSize() : "K80";
    }

    private String buildReceiptPreviewHtml(PrintJobEvent.JobType type, String paperSize, RestaurantSettingResponse settings) {
        boolean isA5 = "A5".equalsIgnoreCase(paperSize);
        boolean isK58 = "K58".equalsIgnoreCase(paperSize);
        boolean isProforma = type == PrintJobEvent.JobType.PROFORMA;

        String bodyWidth = isA5 ? "100%" : isK58 ? "52mm" : "72mm";
        String fontSize = isA5 ? "13px" : isK58 ? "9.5px" : "11px";
        String titleSize = isA5 ? "18px" : isK58 ? "12px" : "14px";
        String totalSize = isA5 ? "16px" : isK58 ? "11.5px" : "13px";
        String pageCss = isA5
                ? "@page { size: A5 portrait; margin: 12mm; }"
                : isK58
                    ? "@page { size: 58mm auto; margin: 2mm; }"
                    : "@page { size: 80mm auto; margin: 3mm; }";

        String storeName = esc(orDefault(settings.getRestaurantName(), "Nhà hàng ROMS"));
        String address = esc(orDefault(settings.getAddress(), "123 Đường Ẩm Thực, TP. Hồ Chí Minh"));
        String phone = esc(orDefault(settings.getPhone(), "0901 234 567"));
        String footer = esc(orDefault(settings.getReceiptFooter(), "Cảm ơn Quý khách và Hẹn gặp lại!"));
        String docTitle = isProforma ? "PHIẾU TẠM TÍNH" : "HÓA ĐƠN THANH TOÁN";

        return """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8">
                  <title>%s - Bàn T01</title>
                  <style>
                    %s
                    * { box-sizing: border-box; }
                    body {
                      font-family: 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;
                      font-size: %s;
                      line-height: 1.4;
                      color: #000;
                      width: %s;
                      margin: 0 auto;
                      padding: 4px;
                    }
                    .text-center { text-align: center; }
                    .text-right { text-align: right; }
                    .text-left { text-align: left; }
                    .font-bold { font-weight: bold; }
                    .divider { border-top: 1px dashed #000; margin: 6px 0; }
                    .divider-double { border-top: 2px double #000; margin: 6px 0; }
                    .store-name { font-size: %s; font-weight: 800; text-transform: uppercase; margin-bottom: 2px; }
                    .receipt-title { font-size: %s; font-weight: 800; margin: 6px 0 4px 0; letter-spacing: 0.5px; }
                    .meta-table { width: 100%%; margin: 4px 0; font-size: %s; }
                    .meta-table td { padding: 1px 0; vertical-align: top; }
                    .items-table { width: 100%%; border-collapse: collapse; margin: 4px 0; font-size: %s; }
                    .items-table th { border-bottom: 1px dashed #000; padding: 4px 0; font-weight: bold; }
                    .items-table td { padding: 3px 0; vertical-align: top; }
                    .summary-table { width: 100%%; margin: 4px 0; font-size: %s; }
                    .summary-table td { padding: 2px 0; vertical-align: top; word-break: break-word; }
                    .summary-table td.text-right { white-space: nowrap; padding-left: 8px; }
                    .total-row { font-size: %s; font-weight: 800; }
                    .footer-text { font-style: italic; margin-top: 6px; font-size: %s; color: #333; }
                    @media screen {
                      body { padding: 20px; box-shadow: 0 0 10px rgba(0,0,0,0.15); background: #fff; }
                    }
                  </style>
                </head>
                <body>
                  <div class="text-center">
                    <div class="store-name">%s</div>
                    %s
                    %s
                  </div>
                  <div class="divider"></div>
                  <div class="text-center receipt-title">%s</div>
                  <table class="meta-table">
                    <tr><td class="font-bold">Bàn: Bàn T01</td></tr>
                    %s
                    <tr><td>Thu ngân: Thu ngân mẫu</td></tr>
                    <tr><td>Thời gian vào: 17:15 28/11/2026</td></tr>
                    <tr><td>Thời gian ra: 18:30 28/11/2026</td></tr>
                  </table>
                  <div class="divider"></div>
                  <table class="items-table">
                    <thead>
                      <tr>
                        <th class="text-left" style="width: 8%%">#</th>
                        <th class="text-left" style="width: 44%%">Món</th>
                        <th class="text-center" style="width: 12%%">SL</th>
                        <th class="text-right" style="width: 18%%">Đ.Giá</th>
                        <th class="text-right" style="width: 18%%">T.Tiền</th>
                      </tr>
                    </thead>
                    <tbody>
                      <tr>
                        <td>1</td>
                        <td>Phở bò đặc biệt</td>
                        <td class="text-center font-bold">2</td>
                        <td class="text-right">65.000</td>
                        <td class="text-right font-bold">130.000</td>
                      </tr>
                      <tr>
                        <td>2</td>
                        <td>Trà đào cam sả</td>
                        <td class="text-center font-bold">2</td>
                        <td class="text-right">35.000</td>
                        <td class="text-right font-bold">70.000</td>
                      </tr>
                    </tbody>
                  </table>
                  <div class="divider"></div>
                  <table class="summary-table">
                    <tr><td>Tổng tiền món:</td><td class="text-right font-bold">200.000&nbsp;₫</td></tr>
                    <tr><td>Khuyến mãi (GIAM10):</td><td class="text-right font-bold">-20.000&nbsp;₫</td></tr>
                    <tr><td>Phụ phí (Phục vụ VIP):</td><td class="text-right font-bold">+10.000&nbsp;₫</td></tr>
                    <tr><td>Thuế VAT (8%%):</td><td class="text-right font-bold">16.000&nbsp;₫</td></tr>
                  </table>
                  <div class="divider-double"></div>
                  <table class="summary-table">
                    <tr class="total-row"><td>TỔNG THANH TOÁN:</td><td class="text-right">206.000&nbsp;₫</td></tr>
                    %s
                  </table>
                  <div class="divider"></div>
                  <div class="text-center footer-text">
                    %s
                    <div>%s</div>
                  </div>
                </body>
                </html>
                """.formatted(
                docTitle, pageCss, fontSize, bodyWidth, titleSize, titleSize, fontSize, fontSize, fontSize,
                totalSize, isK58 ? "8.5px" : "9.5px",
                storeName,
                address.isBlank() ? "" : "<div>" + address + "</div>",
                phone.isBlank() ? "" : "<div>Hotline: " + phone + "</div>",
                docTitle,
                isProforma ? "" : "<tr><td>Mã HĐ: BILL-20261128-0001</td></tr>",
                isProforma ? "" : "<tr style=\"font-size: " + (isK58 ? "8.5px" : "10px") + "; font-weight: normal;\"><td>- Tiền mặt:</td><td class=\"text-right\">206.000&nbsp;₫</td></tr>",
                isProforma ? "<div>(Phiếu tạm tính dùng đối soát trước khi thanh toán)</div>" : "",
                footer
        );
    }

    private String buildKitchenTicketPreviewHtml(PrintJobEvent.JobType type, String paperSize) {
        boolean isA5 = "A5".equalsIgnoreCase(paperSize);
        boolean isK58 = "K58".equalsIgnoreCase(paperSize);
        boolean isOrder = type == PrintJobEvent.JobType.KITCHEN_ORDER;

        String bodyWidth = isA5 ? "100%" : isK58 ? "52mm" : "72mm";
        String fontSize = isA5 ? "13px" : isK58 ? "10px" : "11.5px";
        String tableTitleSize = isA5 ? "20px" : isK58 ? "15px" : "17px";
        String statusBannerSize = isA5 ? "22px" : isK58 ? "15px" : "18px";
        String pageCss = isA5
                ? "@page { size: A5 portrait; margin: 10mm; }"
                : isK58
                    ? "@page { size: 58mm auto; margin: 2mm; }"
                    : "@page { size: 80mm auto; margin: 3mm; }";

        String docTitle = isOrder ? "PHIẾU ORDER BẾP" : "PHIẾU RA MÓN";
        String bannerText = isOrder ? "--- ORDER MỚI VÀO BẾP ---" : "--- ĐÃ XONG ---";
        String footerLabel = isOrder ? "Giờ nhận đơn" : "Giờ hoàn tất";

        return """
                <!DOCTYPE html>
                <html>
                <head>
                  <meta charset="utf-8">
                  <title>%s - Bàn T01</title>
                  <style>
                    %s
                    * { box-sizing: border-box; }
                    body {
                      font-family: 'Segoe UI', Roboto, Helvetica, Arial, sans-serif;
                      font-size: %s;
                      line-height: 1.4;
                      color: #000;
                      width: %s;
                      margin: 0 auto;
                      padding: 4px;
                    }
                    .text-center { text-align: center; }
                    .text-right { text-align: right; }
                    .table-header { font-size: %s; font-weight: 800; margin-bottom: 2px; }
                    .meta { font-size: %s; margin-bottom: 2px; }
                    .banner { font-size: %s; font-weight: 800; margin: 6px 0; letter-spacing: 0.5px; }
                    .divider { border-top: 1px dashed #000; margin: 6px 0; }
                    .divider-solid { border-top: 1px solid #000; margin: 4px 0; }
                    table { width: 100%%; border-collapse: collapse; }
                    th { text-align: left; font-size: %s; padding-bottom: 4px; }
                    td { padding: 4px 0; vertical-align: top; font-size: %s; font-weight: 700; }
                    .note { font-size: %s; font-weight: 400; font-style: italic; margin-top: 2px; }
                    .footer { font-size: %s; font-style: italic; margin-top: 6px; }
                    @media screen {
                      body { padding: 20px; box-shadow: 0 0 10px rgba(0,0,0,0.15); background: #fff; }
                    }
                  </style>
                </head>
                <body>
                  <div class="text-center">
                    <div class="table-header">BÀN: Bàn T01</div>
                    <div class="meta">Mã order: #1024</div>
                    <div class="meta">Đặt lúc: 18:30 28/11/2026</div>
                    <div class="banner">%s</div>
                  </div>
                  <div class="divider"></div>
                  <table>
                    <thead>
                      <tr>
                        <th style="width: 78%%">Tên món</th>
                        <th class="text-right" style="width: 22%%">SL</th>
                      </tr>
                    </thead>
                    <tbody>
                      <tr><td colspan="2" style="padding: 0;"><div class="divider-solid"></div></td></tr>
                      <tr>
                        <td>
                          <div>Phở bò đặc biệt</div>
                          <div class="note">* Ghi chú: Ít hành, nhiều nước dùng</div>
                        </td>
                        <td class="text-right">x2</td>
                      </tr>
                      <tr>
                        <td><div>Gỏi cuốn tôm thịt</div></td>
                        <td class="text-right">x1</td>
                      </tr>
                    </tbody>
                  </table>
                  <div class="divider"></div>
                  <div class="text-center footer">%s: 18:32 28/11/2026</div>
                </body>
                </html>
                """.formatted(
                docTitle, pageCss, fontSize, bodyWidth, tableTitleSize,
                isK58 ? "9px" : "10.5px",
                statusBannerSize,
                isK58 ? "9.5px" : "11px",
                isK58 ? "11px" : "12.5px",
                isK58 ? "9px" : "10.5px",
                isK58 ? "8.5px" : "10px",
                bannerText,
                footerLabel
        );
    }

    private static String orDefault(String val, String fallback) {
        return (val != null && !val.isBlank()) ? val : fallback;
    }

    private static String esc(String val) {
        return HtmlUtils.htmlEscape(val);
    }
}
