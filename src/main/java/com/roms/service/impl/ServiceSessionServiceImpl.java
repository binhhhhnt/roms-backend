package com.roms.service.impl;

import com.roms.common.PageResponse;
import com.roms.dto.event.SessionStatusChangedEvent;
import com.roms.dto.event.TableTransferEvent;
import com.roms.dto.request.MergeTablesRequest;
import com.roms.dto.request.TransferTableRequest;
import com.roms.dto.response.ServiceSessionResponse;
import com.roms.dto.response.TableTransferHistoryResponse;
import com.roms.entity.OrderItem;
import com.roms.entity.RestaurantTable;
import com.roms.entity.ServiceSession;
import com.roms.entity.TableTransferHistory;
import com.roms.entity.User;
import com.roms.enums.OrderItemStatus;
import com.roms.enums.OrderStatus;
import com.roms.enums.QrOrderRequestStatus;
import com.roms.enums.ServiceSessionStatus;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.exception.UnauthorizedException;
import com.roms.mapper.TableMapper;
import com.roms.repository.BillItemRepository;
import com.roms.repository.BillRepository;
import com.roms.repository.OrderItemRepository;
import com.roms.repository.OrderRepository;
import com.roms.repository.QrOrderRequestRepository;
import com.roms.repository.RestaurantTableRepository;
import com.roms.repository.ServiceSessionRepository;
import com.roms.repository.TableTransferHistoryRepository;
import com.roms.repository.UserRepository;
import com.roms.security.SecurityUtils;
import com.roms.security.UserPrincipal;
import com.roms.service.ServiceSessionService;
import com.roms.service.SessionCodeGenerator;
import com.roms.websocket.StompDestinations;
import com.roms.websocket.StompEventPublisher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Service triển khai nghiệp vụ Quản lý Phiên phục vụ (Service Session) và
 * Chuyển bàn (Table Transfer).
 * Đảm bảo các quy tắc nghiệp vụ cốt lõi:
 * - Mỗi bàn chỉ có tối đa 1 phiên ACTIVE tại một thời điểm (được bảo vệ cả ở
 * tầng service và DB unique partial index).
 * - Bàn bị vô hiệu hóa (is_active = false) không được phép mở phiên hoặc chuyển
 * đến.
 * - Tài khoản tablet (TABLE_ACCOUNT) chỉ được thao tác trên chính bàn được gán
 * (users.table_id == tableId).
 * - Không được đóng phiên khi vẫn còn đơn hàng chưa hoàn tất (trạng thái
 * PENDING hoặc COOKING).
 * - Khi mở phiên, đóng phiên, hoặc chuyển bàn, sự kiện STOMP WebSocket được
 * phát sau khi giao dịch cơ sở dữ liệu đã commit thành công.
 */
@Slf4j
@Service
public class ServiceSessionServiceImpl implements ServiceSessionService {

        private final ServiceSessionRepository sessionRepository;
        private final RestaurantTableRepository tableRepository;
        private final TableTransferHistoryRepository transferHistoryRepository;
        private final UserRepository userRepository;
        private final OrderRepository orderRepository;
        private final BillRepository billRepository;
        private final QrOrderRequestRepository qrOrderRequestRepository;
        private final StompEventPublisher stompEventPublisher;
        private final TableMapper tableMapper;
        private final SessionCodeGenerator sessionCodeGenerator;

        @org.springframework.beans.factory.annotation.Autowired(required = false)
        private OrderItemRepository orderItemRepository;

        @org.springframework.beans.factory.annotation.Autowired(required = false)
        private BillItemRepository billItemRepository;

        public ServiceSessionServiceImpl(ServiceSessionRepository sessionRepository,
                        RestaurantTableRepository tableRepository,
                        TableTransferHistoryRepository transferHistoryRepository,
                        UserRepository userRepository,
                        OrderRepository orderRepository,
                        BillRepository billRepository,
                        QrOrderRequestRepository qrOrderRequestRepository,
                        StompEventPublisher stompEventPublisher,
                        TableMapper tableMapper,
                        SessionCodeGenerator sessionCodeGenerator) {
                this.sessionRepository = sessionRepository;
                this.tableRepository = tableRepository;
                this.transferHistoryRepository = transferHistoryRepository;
                this.userRepository = userRepository;
                this.orderRepository = orderRepository;
                this.billRepository = billRepository;
                this.qrOrderRequestRepository = qrOrderRequestRepository;
                this.stompEventPublisher = stompEventPublisher;
                this.tableMapper = tableMapper;
                this.sessionCodeGenerator = sessionCodeGenerator;
        }

        /**
         * Mở một phiên phục vụ mới trên bàn ăn chỉ định.
         * 
         * Quy tắc nghiệp vụ:
         * 1. Xác thực người dùng hiện tại (bắt buộc đăng nhập).
         * 2. Bàn ăn phải tồn tại và đang hoạt động (isActive = true).
         * 3. Nếu người dùng là tài khoản máy tính bảng (TABLE_ACCOUNT), chỉ được mở
         * phiên cho bàn được gán.
         * 4. Bàn không được có phiên nào đang ACTIVE (tránh mở trùng lặp).
         * 5. Tạo mới phiên phục vụ với trạng thái ACTIVE và lưu vào DB.
         * 6. Phát sự kiện WebSocket SessionStatusChangedEvent tới kênh /topic/tables
         * sau khi commit để cập nhật sơ đồ bàn.
         *
         * @param tableId Mã ID của bàn ăn cần mở phiên
         * @return ServiceSessionResponse Thông tin chi tiết phiên vừa mở
         * @throws UnauthorizedException     Nếu người dùng chưa đăng nhập
         * @throws ResourceNotFoundException Nếu bàn hoặc user không tồn tại
         * @throws BusinessRuleException     Nếu bàn đang bị khóa, bàn khác quyền
         *                                   tablet, hoặc đã có phiên active
         */
        @Override
        @Transactional
        public ServiceSessionResponse openSession(Long tableId) {
                // 1. Lấy thông tin tài khoản đang thực hiện thao tác
                UserPrincipal principal = SecurityUtils.getCurrentUserPrincipal()
                                .orElseThrow(() -> new UnauthorizedException("User not authenticated"));

                // 2. Tìm kiếm bàn ăn trong cơ sở dữ liệu
                RestaurantTable table = tableRepository.findById(tableId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "TABLE_NOT_FOUND",
                                                "Table not found with id: " + tableId));

                // 3. Kiểm tra bàn ăn có đang hoạt động hay đang ngừng phục vụ
                if (!Boolean.TRUE.equals(table.getIsActive())) {
                        throw new BusinessRuleException(
                                        "Cannot open session on inactive table: " + table.getTableCode(),
                                        "TABLE_INACTIVE");
                }

                // 3.1. Kiểm tra tài khoản máy tính bảng của bàn: nếu tài khoản bàn đang bị khóa
                // thì không thể mở phiên phục vụ
                userRepository.findByTableId(tableId).ifPresent(tableUser -> {
                        if (Boolean.FALSE.equals(tableUser.getIsActive())) {
                                throw new BusinessRuleException(
                                                "Không thể mở phiên phục vụ cho bàn có tài khoản máy tính bảng đang bị khóa ("
                                                                + table.getTableCode() + ").",
                                                "TABLE_ACCOUNT_LOCKED");
                        }
                });

                // 4. Kiểm tra phân quyền: Tablet chỉ được mở phiên tại chính bàn được phân công
                if (principal.getRole() == UserRole.TABLE_ACCOUNT) {
                        if (principal.getTableId() == null || !principal.getTableId().equals(tableId)) {
                                throw new BusinessRuleException(
                                                "TABLE_ACCOUNT can only open sessions on their assigned table",
                                                "TABLE_NOT_ASSIGNED");
                        }
                }

                // 5. Kiểm tra bàn đã có phiên phục vụ nào đang ACTIVE hay chưa (kể cả đang gộp vào bàn khác)
                boolean hasActiveSession = sessionRepository.existsByTableIdAndStatus(tableId,
                                ServiceSessionStatus.ACTIVE)
                                || (table.getMergedIntoSession() != null
                                                && table.getMergedIntoSession().getStatus() == ServiceSessionStatus.ACTIVE);
                if (hasActiveSession) {
                        throw new BusinessRuleException(
                                        "Table " + table.getTableCode() + " already has an active service session",
                                        "SESSION_ALREADY_ACTIVE");
                }

                // 6. Lấy thực thể User mở phiên phục vụ để gán vào quan hệ audit
                User openedByUser = userRepository.findById(principal.getId())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "USER_NOT_FOUND",
                                                "User not found with id: " + principal.getId()));

                // 7. Tạo mới và lưu phiên phục vụ
                ServiceSession session = ServiceSession.builder()
                                .sessionCode(sessionCodeGenerator.nextSessionCode())
                                .table(table)
                                .status(ServiceSessionStatus.ACTIVE)
                                .openedBy(openedByUser)
                                .build();

                ServiceSession savedSession = sessionRepository.save(session);
                log.info("Opened service session id: {} for table: {} by user: {}",
                                savedSession.getId(), table.getTableCode(), principal.getUsername());

                // 8. Phát sự kiện STOMP realtime sau khi commit thành công
                stompEventPublisher.publishAfterCommit(
                                StompDestinations.tables(),
                                SessionStatusChangedEvent.builder()
                                                .sessionId(savedSession.getId())
                                                .tableId(table.getId())
                                                .tableName(table.getTableCode())
                                                .status(ServiceSessionStatus.ACTIVE)
                                                .occurredAt(savedSession.getOpenedAt())
                                                .build());

                return tableMapper.toSessionResponse(savedSession);
        }

        /**
         * Đóng phiên phục vụ hiện tại của bàn ăn.
         * 
         * Quy tắc nghiệp vụ:
         * 1. Xác thực người dùng hiện tại.
         * 2. Phiên phục vụ phải tồn tại và đang ở trạng thái ACTIVE (không được đóng
         * lại phiên đã đóng).
         * 3. Tài khoản máy tính bảng chỉ được đóng phiên trên bàn của chính mình.
         * 4. Kiểm tra đơn hàng: Toàn bộ đơn hàng thuộc phiên phải đã hoàn tất
         * (COMPLETED) hoặc bị hủy (CANCELLED).
         * Nếu còn bất kỳ đơn hàng nào đang PENDING hoặc COOKING, từ chối đóng phiên với
         * mã lỗi 409 Conflict.
         * 5. Cập nhật trạng thái phiên sang CLOSED, ghi nhận thời gian đóng và người
         * đóng.
         * 6. Phát sự kiện WebSocket SessionStatusChangedEvent tới /topic/tables sau khi
         * commit.
         *
         * @param sessionId Mã ID của phiên phục vụ cần đóng
         * @return ServiceSessionResponse Thông tin chi tiết phiên sau khi đóng
         * @throws UnauthorizedException     Nếu người dùng chưa đăng nhập
         * @throws ResourceNotFoundException Nếu phiên hoặc user không tồn tại
         * @throws BusinessRuleException     Nếu phiên đã đóng, sai quyền tablet, hoặc
         *                                   còn đơn hàng chưa kết thúc
         */
        @Override
        @Transactional
        public ServiceSessionResponse closeSession(Long sessionId) {
                // 1. Lấy thông tin tài khoản hiện tại
                UserPrincipal principal = SecurityUtils.getCurrentUserPrincipal()
                                .orElseThrow(() -> new UnauthorizedException("User not authenticated"));

                // 2. Tìm kiếm phiên phục vụ kèm thông tin bàn và tài khoản liên quan
                ServiceSession session = sessionRepository.findByIdWithDetails(sessionId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "SERVICE_SESSION_NOT_FOUND",
                                                "Service session not found with id: " + sessionId));

                // 3. Kiểm tra trạng thái phiên: chỉ được đóng phiên đang ACTIVE
                if (session.getStatus() != ServiceSessionStatus.ACTIVE) {
                        throw new BusinessRuleException(
                                        "Service session is already closed",
                                        "SESSION_ALREADY_CLOSED");
                }

                // 4. Tablet chỉ được đóng phiên của chính bàn được phân công
                if (principal.getRole() == UserRole.TABLE_ACCOUNT) {
                        if (principal.getTableId() == null
                                        || !principal.getTableId().equals(session.getTable().getId())) {
                                throw new BusinessRuleException(
                                                "TABLE_ACCOUNT can only close sessions on their assigned table",
                                                "TABLE_NOT_ASSIGNED");
                        }
                }

                // 4.1. Kiểm tra đơn QR đang chờ xác nhận
                if (qrOrderRequestRepository.existsByServiceSessionIdAndStatus(
                                sessionId, QrOrderRequestStatus.PENDING_CONFIRMATION)) {
                        throw new BusinessRuleException(
                                        "Bàn vẫn còn yêu cầu gọi món QR đang chờ xác nhận. Vui lòng xác nhận hoặc hủy trước khi đóng phiên.",
                                        "PENDING_QR_ORDERS_EXIST");
                }

                // 5. Kiểm tra đóng phiên: Chỉ cho phép đóng khi không còn món chưa thanh toán hoặc chưa hủy/trả
                boolean hasNonCancelledOrders = orderRepository.existsByServiceSessionIdAndStatusNot(sessionId,
                                OrderStatus.CANCELLED);
                if (hasNonCancelledOrders) {
                        boolean hasUnbilledOrUnfinished = true;
                        if (orderItemRepository != null && billItemRepository != null) {
                                List<OrderItem> allItems = orderItemRepository.findAllBySessionIdWithMenuItem(sessionId);
                                Map<Long, Integer> billedMap = new java.util.HashMap<>();
                                for (Object[] row : billItemRepository.sumBilledQuantitiesBySessionId(sessionId)) {
                                        billedMap.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
                                }
                                hasUnbilledOrUnfinished = allItems.stream().anyMatch(i -> {
                                        if (i.getStatus() == OrderItemStatus.PENDING
                                                        || i.getStatus() == OrderItemStatus.COOKING
                                                        || i.getStatus() == OrderItemStatus.READY) {
                                                return true;
                                        }
                                        if (i.getStatus() == OrderItemStatus.COMPLETED) {
                                                int returned = i.getReturnedQuantity() != null ? i.getReturnedQuantity() : 0;
                                                int effective = (i.getQuantity() != null ? i.getQuantity() : 0) - returned;
                                                int billed = billedMap.getOrDefault(i.getId(), 0);
                                                return (effective - billed) > 0;
                                        }
                                        return false;
                                });
                        }
                        if (hasUnbilledOrUnfinished) {
                                throw new BusinessRuleException(
                                                "Bàn đã phát sinh đơn hàng chưa thanh toán hết, không thể đóng. Vui lòng thực hiện tính tiền hoặc hủy toàn bộ đơn trước.",
                                                "SESSION_CANNOT_CLOSE_WITHOUT_BILL");
                        }
                }

                // 6. Ghi nhận người đóng và thời điểm đóng phiên
                User closedByUser = userRepository.findById(principal.getId())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "USER_NOT_FOUND",
                                                "User not found with id: " + principal.getId()));

                session.setStatus(ServiceSessionStatus.CLOSED);
                session.setClosedAt(LocalDateTime.now());
                session.setClosedBy(closedByUser);

                ServiceSession savedSession = sessionRepository.save(session);

                // Giải phóng tất cả các bàn phụ đang gộp vào phiên này
                List<RestaurantTable> mergedTables = tableRepository
                                .findByMergedIntoSessionIdForUpdateOrderByIdAsc(savedSession.getId());
                if (!mergedTables.isEmpty()) {
                        for (RestaurantTable mergedTable : mergedTables) {
                                mergedTable.setMergedIntoSession(null);
                        }
                        tableRepository.saveAll(mergedTables);
                }

                log.info("Closed service session id: {} for table: {} by user: {}",
                                savedSession.getId(), session.getTable().getTableCode(), principal.getUsername());

                // 7. Phát sự kiện STOMP realtime cập nhật bàn trống sau khi commit
                SessionStatusChangedEvent sessionClosedEvent = SessionStatusChangedEvent.builder()
                                .sessionId(savedSession.getId())
                                .tableId(session.getTable().getId())
                                .tableName(session.getTable().getTableCode())
                                .status(ServiceSessionStatus.CLOSED)
                                .occurredAt(savedSession.getClosedAt())
                                .build();

                stompEventPublisher.publishAfterCommit(
                                StompDestinations.tables(),
                                sessionClosedEvent);
                for (RestaurantTable mergedTable : mergedTables) {
                        stompEventPublisher.publishAfterCommit(
                                        StompDestinations.tables(),
                                        SessionStatusChangedEvent.builder()
                                                        .sessionId(savedSession.getId())
                                                        .tableId(mergedTable.getId())
                                                        .tableName(mergedTable.getTableCode())
                                                        .status(ServiceSessionStatus.CLOSED)
                                                        .occurredAt(session.getClosedAt())
                                                        .build());
                }
                stompEventPublisher.publishAfterCommit(
                                StompDestinations.sessionOrders(savedSession.getId()),
                                sessionClosedEvent);

                return tableMapper.toSessionResponse(savedSession);
        }

        /**
         * Lấy thông tin chi tiết của một phiên phục vụ theo ID.
         *
         * @param sessionId Mã ID của phiên phục vụ
         * @return ServiceSessionResponse DTO chứa dữ liệu phiên phục vụ
         * @throws ResourceNotFoundException Nếu không tìm thấy phiên phục vụ
         */
        @Override
        @Transactional(readOnly = true)
        public ServiceSessionResponse getSessionById(Long sessionId) {
                ServiceSession session = sessionRepository.findByIdWithDetails(sessionId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "SERVICE_SESSION_NOT_FOUND",
                                                "Service session not found with id: " + sessionId));
                return tableMapper.toSessionResponse(session);
        }

        /**
         * Lấy danh sách phiên phục vụ có hỗ trợ phân trang và bộ lọc theo bàn hoặc
         * trạng thái.
         *
         * @param tableId  Mã ID của bàn ăn (tùy chọn)
         * @param status   Trạng thái phiên phục vụ (ACTIVE hoặc CLOSED - tùy chọn)
         * @param pageable Thông tin phân trang và sắp xếp
         * @return PageResponse<ServiceSessionResponse> Danh sách phân trang phiên phục
         *         vụ
         */
        @Override
        @Transactional(readOnly = true)
        public PageResponse<ServiceSessionResponse> getSessions(Long tableId, ServiceSessionStatus status,
                        String search, Pageable pageable) {
                return getSessions(tableId, status, search, null, null, pageable);
        }

        @Override
        @Transactional(readOnly = true)
        public PageResponse<ServiceSessionResponse> getSessions(Long tableId, ServiceSessionStatus status,
                        String search, java.time.LocalDate fromDate, java.time.LocalDate toDate, Pageable pageable) {
                if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
                        throw new com.roms.exception.ValidationException(
                                        "INVALID_DATE_RANGE",
                                        "Ngày kết thúc không được trước ngày bắt đầu",
                                        null);
                }
                String trimmedSearch = (search != null && !search.trim().isEmpty()) ? search.trim() : null;
                java.time.LocalDateTime fromDateTime = fromDate != null
                                ? fromDate.atStartOfDay()
                                : java.time.LocalDateTime.of(1970, 1, 1, 0, 0);
                java.time.LocalDateTime toDateTime = toDate != null
                                ? toDate.plusDays(1).atStartOfDay()
                                : java.time.LocalDateTime.of(2999, 12, 31, 0, 0);
                Page<ServiceSession> sessionPage = sessionRepository.findWithFilters(
                                tableId, status, trimmedSearch, fromDateTime, toDateTime, pageable);
                return PageResponse.from(sessionPage, tableMapper::toSessionResponse);
        }

        /**
         * Chuyển phiên phục vụ đang hoạt động sang một bàn ăn khác.
         * 
         * Quy tắc nghiệp vụ:
         * 1. Xác thực người dùng thực hiện (nhân viên hoặc chủ quán).
         * 2. Phiên phục vụ phải đang ACTIVE.
         * 3. Không được chuyển sang cùng một bàn ban đầu.
         * 4. Bàn đích phải tồn tại và đang hoạt động (isActive = true).
         * 5. Bàn đích hiện tại phải trống (không có bất kỳ phiên nào đang ACTIVE).
         * 6. Lưu bản ghi lịch sử chuyển bàn vào table_transfer_history.
         * 7. Cập nhật con trỏ bàn ăn của phiên phục vụ sang bàn đích.
         * 8. Phát sự kiện STOMP TableTransferEvent tới kênh /topic/tables sau khi
         * commit.
         *
         * @param sessionId Mã ID của phiên phục vụ cần chuyển
         * @param request   Yêu cầu chuyển bàn chứa toTableId
         * @return ServiceSessionResponse Thông tin phiên phục vụ sau khi chuyển sang
         *         bàn mới
         * @throws UnauthorizedException     Nếu người dùng chưa đăng nhập
         * @throws ResourceNotFoundException Nếu phiên hoặc bàn đích không tồn tại
         * @throws BusinessRuleException     Nếu phiên đã đóng, chuyển cùng bàn, hoặc
         *                                   bàn đích không khả dụng/đang có khách
         */
        @Override
        @Transactional
        public ServiceSessionResponse transferTable(Long sessionId, TransferTableRequest request) {
                // 1. Xác thực người dùng
                UserPrincipal principal = SecurityUtils.getCurrentUserPrincipal()
                                .orElseThrow(() -> new UnauthorizedException("User not authenticated"));

                // 2. Tìm kiếm phiên phục vụ cần chuyển
                ServiceSession session = sessionRepository.findByIdWithDetails(sessionId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "SERVICE_SESSION_NOT_FOUND",
                                                "Service session not found with id: " + sessionId));

                // 3. Chỉ được chuyển phiên đang ACTIVE
                if (session.getStatus() != ServiceSessionStatus.ACTIVE) {
                        throw new BusinessRuleException(
                                        "Cannot transfer a closed service session",
                                        "SESSION_NOT_ACTIVE");
                }

                RestaurantTable primaryFromTable = session.getTable();
                Long toTableId = request.getToTableId();
                Long requestedFromId = request.getFromTableId() != null
                                ? request.getFromTableId()
                                : primaryFromTable.getId();

                // 4. Kiểm tra bàn đích không được trùng bàn xuất phát
                if (requestedFromId.equals(toTableId)) {
                        throw new BusinessRuleException(
                                        "Cannot transfer to the same table",
                                        "TRANSFER_SAME_TABLE");
                }

                // 5. Khóa bàn xuất phát và bàn đích theo thứ tự id ASC để chống deadlock
                List<Long> lockTableIds = java.util.List.of(requestedFromId, toTableId).stream()
                                .distinct()
                                .sorted()
                                .toList();
                Map<Long, RestaurantTable> lockedTableMap = tableRepository
                                .findByIdInForUpdateOrderByIdAsc(lockTableIds)
                                .stream()
                                .collect(Collectors.toMap(RestaurantTable::getId, t -> t));

                RestaurantTable fromTable = lockedTableMap.get(requestedFromId);
                if (fromTable == null) {
                        throw new ResourceNotFoundException(
                                        "TABLE_NOT_FOUND",
                                        "Source table not found with id: " + requestedFromId);
                }

                boolean isPrimaryTransfer = requestedFromId.equals(primaryFromTable.getId());
                boolean isSecondaryMergedTransfer = !isPrimaryTransfer
                                && fromTable.getMergedIntoSession() != null
                                && fromTable.getMergedIntoSession().getId().equals(sessionId);

                if (!isPrimaryTransfer && !isSecondaryMergedTransfer) {
                        throw new BusinessRuleException(
                                        "Source table does not belong to this service session",
                                        "TABLE_NOT_IN_SESSION");
                }

                RestaurantTable toTable = lockedTableMap.get(toTableId);
                if (toTable == null) {
                        throw new ResourceNotFoundException(
                                        "TABLE_NOT_FOUND",
                                        "Target table not found with id: " + toTableId);
                }

                if (!Boolean.TRUE.equals(toTable.getIsActive())) {
                        throw new BusinessRuleException(
                                        "Cannot transfer to inactive table: " + toTable.getTableCode(),
                                        "TARGET_TABLE_INACTIVE");
                }

                // Kiểm tra tài khoản máy tính bảng của bàn đích: nếu tài khoản bàn đang bị khóa
                // thì không thể chuyển bàn
                userRepository.findByTableId(toTableId).ifPresent(targetTableUser -> {
                        if (Boolean.FALSE.equals(targetTableUser.getIsActive())) {
                                throw new BusinessRuleException(
                                                "Không thể chuyển bàn sang bàn có tài khoản máy tính bảng đang bị khóa ("
                                                                + toTable.getTableCode() + ").",
                                                "TARGET_TABLE_ACCOUNT_LOCKED");
                        }
                });

                // 6. Kiểm tra bàn đích có đang có phiên ACTIVE nào khác không (kể cả đang gộp)
                boolean targetHasActiveSession = sessionRepository.existsByTableIdAndStatus(toTableId,
                                ServiceSessionStatus.ACTIVE)
                                || (toTable.getMergedIntoSession() != null
                                                && toTable.getMergedIntoSession().getStatus() == ServiceSessionStatus.ACTIVE);
                if (targetHasActiveSession) {
                        throw new BusinessRuleException(
                                        "Target table " + toTable.getTableCode()
                                                        + " already has an active service session",
                                        "TARGET_TABLE_OCCUPIED");
                }

                User transferredByUser = userRepository.findById(principal.getId())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "USER_NOT_FOUND",
                                                "User not found with id: " + principal.getId()));

                // 7. Ghi nhận lịch sử chuyển bàn
                TableTransferHistory transferHistory = TableTransferHistory.builder()
                                .serviceSession(session)
                                .fromTable(fromTable)
                                .toTable(toTable)
                                .transferredBy(transferredByUser)
                                .build();
                TableTransferHistory savedHistory = transferHistoryRepository.save(transferHistory);

                // 8. Cập nhật bàn mới: nếu là bàn phụ trong nhóm gộp thì chỉ chuyển riêng bàn phụ đó
                ServiceSession savedSession;
                if (isSecondaryMergedTransfer) {
                        fromTable.setMergedIntoSession(null);
                        toTable.setMergedIntoSession(session);
                        tableRepository.saveAll(List.of(fromTable, toTable));
                        savedSession = session;
                } else {
                        session.setTable(toTable);
                        savedSession = sessionRepository.save(session);
                }

                log.info("Transferred session id: {} from table {} to table {} by user: {}",
                                sessionId, fromTable.getTableCode(), toTable.getTableCode(), principal.getUsername());

                // 9. Phát sự kiện STOMP realtime cập nhật trạng thái 2 bàn sau khi commit
                stompEventPublisher.publishAfterCommit(
                                StompDestinations.tables(),
                                TableTransferEvent.builder()
                                                .transferHistoryId(savedHistory.getId())
                                                .sessionId(sessionId)
                                                .fromTableId(fromTable.getId())
                                                .fromTableName(fromTable.getTableCode())
                                                .toTableId(toTable.getId())
                                                .toTableName(toTable.getTableCode())
                                                .occurredAt(savedHistory.getTransferredAt())
                                                .build());

                return tableMapper.toSessionResponse(savedSession);
        }

        /**
         * Lấy lịch sử chuyển bàn của một phiên phục vụ cụ thể.
         *
         * @param sessionId Mã ID của phiên phục vụ
         * @param pageable  Thông tin phân trang
         * @return PageResponse<TableTransferHistoryResponse> Lịch sử chuyển bàn phân
         *         trang
         * @throws ResourceNotFoundException Nếu phiên phục vụ không tồn tại
         */
        @Override
        @Transactional
        public ServiceSessionResponse mergeTables(Long sessionId, MergeTablesRequest request) {
                UserPrincipal principal = SecurityUtils.getCurrentUserPrincipal()
                                .orElseThrow(() -> new UnauthorizedException("User not authenticated"));

                User mergedByUser = userRepository.findById(principal.getId())
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "USER_NOT_FOUND",
                                                "User not found with id: " + principal.getId()));

                ServiceSession primaryMeta = sessionRepository.findByIdWithDetails(sessionId)
                                .orElseThrow(() -> new ResourceNotFoundException(
                                                "SERVICE_SESSION_NOT_FOUND",
                                                "Service session not found with id: " + sessionId));

                if (primaryMeta.getStatus() != ServiceSessionStatus.ACTIVE) {
                        throw new BusinessRuleException(
                                        "Cannot merge into a closed service session",
                                        "SESSION_NOT_ACTIVE");
                }

                Long primaryTableId = primaryMeta.getTable().getId();
                Set<Long> targetTableIds = new LinkedHashSet<>(request.getTableIds());
                if (targetTableIds.contains(primaryTableId)) {
                        throw new BusinessRuleException(
                                        "Cannot merge a table into its own session",
                                        "MERGE_SAME_TABLE");
                }

                // 1. Canonical lock order: lock all involved RestaurantTable rows by id ASC
                Set<Long> allTableIds = new HashSet<>(targetTableIds);
                allTableIds.add(primaryTableId);
                List<Long> sortedTableIds = allTableIds.stream().sorted().toList();

                List<RestaurantTable> lockedTables = tableRepository.findByIdInForUpdateOrderByIdAsc(sortedTableIds);
                Map<Long, RestaurantTable> tableById = lockedTables.stream()
                                .collect(Collectors.toMap(RestaurantTable::getId, t -> t));

                if (tableById.size() != sortedTableIds.size()) {
                        throw new ResourceNotFoundException("TABLE_NOT_FOUND", "One or more tables were not found");
                }

                RestaurantTable primaryTable = tableById.get(primaryTableId);
                List<RestaurantTable> targetTables = new ArrayList<>(targetTableIds.size());
                for (Long tid : targetTableIds) {
                        RestaurantTable t = tableById.get(tid);
                        if (!Boolean.TRUE.equals(t.getIsActive())) {
                                throw new BusinessRuleException(
                                                "Cannot merge inactive table: " + t.getTableCode(),
                                                "TARGET_TABLE_INACTIVE");
                        }
                        if (t.getMergedIntoSession() != null
                                        && t.getMergedIntoSession().getStatus() == ServiceSessionStatus.ACTIVE) {
                                throw new BusinessRuleException(
                                                "Bàn " + t.getTableCode() + " đã thuộc một nhóm gộp khác",
                                                "TABLE_ALREADY_MERGED");
                        }
                        targetTables.add(t);
                }

                // 2. Find any ACTIVE sessions on target tables, then lock all sessions by id ASC
                List<ServiceSession> targetActiveSessions = sessionRepository
                                .findByTableIdInAndStatus(targetTableIds, ServiceSessionStatus.ACTIVE);

                Set<Long> allSessionIds = new HashSet<>();
                allSessionIds.add(sessionId);
                for (ServiceSession s : targetActiveSessions) {
                        allSessionIds.add(s.getId());
                }
                List<Long> sortedSessionIds = allSessionIds.stream().sorted().toList();

                List<ServiceSession> lockedSessions = sessionRepository
                                .findByIdInForUpdateOrderByIdAsc(sortedSessionIds);
                Map<Long, ServiceSession> sessionById = lockedSessions.stream()
                                .collect(Collectors.toMap(ServiceSession::getId, s -> s));

                ServiceSession primarySession = sessionById.get(sessionId);
                if (primarySession == null || primarySession.getStatus() != ServiceSessionStatus.ACTIVE) {
                        throw new BusinessRuleException("Primary service session is not ACTIVE", "SESSION_NOT_ACTIVE");
                }

                if (billRepository.existsByServiceSessionIdIn(sortedSessionIds)) {
                        throw new BusinessRuleException(
                                        "Không thể gộp bàn khi đã có hóa đơn tách được thanh toán trong phiên",
                                        "SESSION_HAS_BILLS");
                }

                List<Long> secondarySessionIds = new ArrayList<>();
                List<ServiceSession> secondarySessions = new ArrayList<>();
                for (ServiceSession s : lockedSessions) {
                        if (!s.getId().equals(sessionId)) {
                                if (s.getStatus() != ServiceSessionStatus.ACTIVE) {
                                        throw new BusinessRuleException(
                                                        "Target session is no longer ACTIVE",
                                                        "SESSION_NOT_ACTIVE");
                                }
                                secondarySessionIds.add(s.getId());
                                secondarySessions.add(s);
                        }
                }

                // 3. Reassign orders & QR requests from secondary sessions to primary session in batch
                LocalDateTime now = LocalDateTime.now();
                if (!secondarySessionIds.isEmpty()) {
                        orderRepository.reassignSessionForOrders(secondarySessionIds, primarySession);
                        qrOrderRequestRepository.reassignSessionForQrRequests(secondarySessionIds, primarySession);

                        for (ServiceSession sec : secondarySessions) {
                                sec.setStatus(ServiceSessionStatus.CLOSED);
                                sec.setClosedAt(now);
                                sec.setClosedBy(mergedByUser);
                        }
                        sessionRepository.saveAll(secondarySessions);
                }

                // 4. Mark all target tables as merged into primarySession
                for (RestaurantTable targetTable : targetTables) {
                        targetTable.setMergedIntoSession(primarySession);
                }
                tableRepository.saveAll(targetTables);

                log.info("Merged tables {} into primary table {} (sessionId={}) by user {}",
                                targetTables.stream().map(RestaurantTable::getTableCode).toList(),
                                primaryTable.getTableCode(), primarySession.getId(), principal.getUsername());

                // 5. Publish STOMP updates
                for (RestaurantTable targetTable : targetTables) {
                        stompEventPublisher.publishAfterCommit(
                                        StompDestinations.tables(),
                                        SessionStatusChangedEvent.builder()
                                                        .sessionId(primarySession.getId())
                                                        .tableId(targetTable.getId())
                                                        .tableName(targetTable.getTableCode())
                                                        .status(ServiceSessionStatus.ACTIVE)
                                                        .occurredAt(now)
                                                        .build());
                }
                stompEventPublisher.publishAfterCommit(
                                StompDestinations.sessionOrders(primarySession.getId()),
                                SessionStatusChangedEvent.builder()
                                                .sessionId(primarySession.getId())
                                                .tableId(primaryTable.getId())
                                                .tableName(primaryTable.getTableCode())
                                                .status(ServiceSessionStatus.ACTIVE)
                                                .occurredAt(now)
                                                .build());

                return tableMapper.toSessionResponse(primarySession);
        }

        @Override
        @Transactional(readOnly = true)
        public PageResponse<TableTransferHistoryResponse> getTransferHistory(Long sessionId, Pageable pageable) {
                // Kiểm tra phiên phục vụ có tồn tại không
                if (!sessionRepository.existsById(sessionId)) {
                        throw new ResourceNotFoundException("Service session not found with id: " + sessionId);
                }

                Page<TableTransferHistory> historyPage = transferHistoryRepository.findByServiceSessionId(sessionId,
                                pageable);
                return PageResponse.from(historyPage, tableMapper::toTransferHistoryResponse);
        }
}
