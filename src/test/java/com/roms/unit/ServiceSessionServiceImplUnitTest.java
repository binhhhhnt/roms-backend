package com.roms.unit;

import com.roms.dto.event.SessionStatusChangedEvent;
import com.roms.dto.event.TableTransferEvent;
import com.roms.dto.request.TransferTableRequest;
import com.roms.dto.response.ServiceSessionResponse;
import com.roms.entity.RestaurantTable;
import com.roms.entity.ServiceSession;
import com.roms.entity.TableTransferHistory;
import com.roms.entity.User;
import com.roms.enums.OrderStatus;
import com.roms.enums.ServiceSessionStatus;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.mapper.TableMapper;
import com.roms.repository.OrderRepository;
import com.roms.repository.RestaurantTableRepository;
import com.roms.repository.ServiceSessionRepository;
import com.roms.repository.TableTransferHistoryRepository;
import com.roms.repository.UserRepository;
import com.roms.security.UserPrincipal;
import com.roms.service.SessionCodeGenerator;
import com.roms.service.impl.ServiceSessionServiceImpl;
import com.roms.websocket.StompEventPublisher;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServiceSessionServiceImplUnitTest {

    @Mock private ServiceSessionRepository sessionRepository;
    @Mock private RestaurantTableRepository tableRepository;
    @Mock private TableTransferHistoryRepository transferHistoryRepository;
    @Mock private UserRepository userRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private StompEventPublisher stompEventPublisher;
    @Mock private SessionCodeGenerator sessionCodeGenerator;

    private ServiceSessionServiceImpl sessionService;

    @BeforeEach
    void setUp() {
        sessionService = new ServiceSessionServiceImpl(
                sessionRepository, tableRepository, transferHistoryRepository,
                userRepository, orderRepository, stompEventPublisher, new TableMapper(), sessionCodeGenerator
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void mockAuth(Long userId, UserRole role, Long tableId) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(userId).username("u" + userId).role(role).tableId(tableId).active(true).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
    }

    @Test
    @DisplayName("UTCID01 (TC-F017-01) - Staff opens session on active free table and emits STOMP")
    void openSession_StaffValid_OpensAndEmits() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        RestaurantTable table = new RestaurantTable(); table.setId(10L); table.setTableCode("T10"); table.setIsActive(true);
        User staff = new User(); staff.setId(1L);

        when(tableRepository.findById(10L)).thenReturn(Optional.of(table));
        when(userRepository.findByTableId(10L)).thenReturn(Optional.empty());
        when(sessionRepository.existsByTableIdAndStatus(10L, ServiceSessionStatus.ACTIVE)).thenReturn(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(staff));
        when(sessionCodeGenerator.nextSessionCode()).thenReturn("S-20261128-0001");
        when(sessionRepository.save(any(ServiceSession.class))).thenAnswer(inv -> {
            ServiceSession s = inv.getArgument(0); s.setId(100L); return s;
        });

        ServiceSessionResponse res = sessionService.openSession(10L);

        assertThat(res.getSessionCode()).isEqualTo("S-20261128-0001");
        assertThat(res.getStatus()).isEqualTo(ServiceSessionStatus.ACTIVE);
        verify(stompEventPublisher).publishAfterCommit(eq("/topic/tables"), any(SessionStatusChangedEvent.class));
    }

    @Test
    @DisplayName("UTCID02 (TC-F017-02) - TABLE_ACCOUNT opens session on its own assigned table")
    void openSession_TableAccountOwnTable_Succeeds() {
        mockAuth(2L, UserRole.TABLE_ACCOUNT, 10L);
        RestaurantTable table = new RestaurantTable(); table.setId(10L); table.setIsActive(true);
        User tablet = new User(); tablet.setId(2L); tablet.setIsActive(true);

        when(tableRepository.findById(10L)).thenReturn(Optional.of(table));
        when(userRepository.findByTableId(10L)).thenReturn(Optional.of(tablet));
        when(sessionRepository.existsByTableIdAndStatus(10L, ServiceSessionStatus.ACTIVE)).thenReturn(false);
        when(userRepository.findById(2L)).thenReturn(Optional.of(tablet));
        when(sessionCodeGenerator.nextSessionCode()).thenReturn("S-20261128-0002");
        when(sessionRepository.save(any(ServiceSession.class))).thenAnswer(inv -> inv.getArgument(0));

        ServiceSessionResponse res = sessionService.openSession(10L);

        assertThat(res.getStatus()).isEqualTo(ServiceSessionStatus.ACTIVE);
    }

    @Test
    @DisplayName("UTCID03 (TC-F017-03) - Inactive table throws TABLE_INACTIVE")
    void openSession_InactiveTable_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        RestaurantTable table = new RestaurantTable(); table.setId(10L); table.setIsActive(false);
        when(tableRepository.findById(10L)).thenReturn(Optional.of(table));

        assertThatThrownBy(() -> sessionService.openSession(10L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("TABLE_INACTIVE");
    }

    @Test
    @DisplayName("UTCID04 (TC-F017-04) - TABLE_ACCOUNT opening another table throws TABLE_NOT_ASSIGNED")
    void openSession_TableAccountWrongTable_Throws() {
        mockAuth(2L, UserRole.TABLE_ACCOUNT, 99L);
        RestaurantTable table = new RestaurantTable(); table.setId(10L); table.setIsActive(true);
        when(tableRepository.findById(10L)).thenReturn(Optional.of(table));
        when(userRepository.findByTableId(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> sessionService.openSession(10L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("TABLE_NOT_ASSIGNED");
    }

    @Test
    @DisplayName("UTCID05 (TC-F017-05) - Already active session throws SESSION_ALREADY_ACTIVE")
    void openSession_AlreadyActive_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        RestaurantTable table = new RestaurantTable(); table.setId(10L); table.setIsActive(true);
        when(tableRepository.findById(10L)).thenReturn(Optional.of(table));
        when(userRepository.findByTableId(10L)).thenReturn(Optional.empty());
        when(sessionRepository.existsByTableIdAndStatus(10L, ServiceSessionStatus.ACTIVE)).thenReturn(true);

        assertThatThrownBy(() -> sessionService.openSession(10L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("SESSION_ALREADY_ACTIVE");
    }

    @Test
    @DisplayName("UTCID01 (TC-F018-01) - Staff closes ACTIVE session with no non-CANCELLED orders")
    void closeSession_Valid_ClosesAndEmits2Events() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        RestaurantTable table = new RestaurantTable(); table.setId(10L);
        ServiceSession session = new ServiceSession();
        session.setId(100L); session.setStatus(ServiceSessionStatus.ACTIVE); session.setTable(table);
        User staff = new User(); staff.setId(1L);

        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(session));
        when(orderRepository.existsByServiceSessionIdAndStatusNot(100L, OrderStatus.CANCELLED)).thenReturn(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(staff));
        when(sessionRepository.save(any(ServiceSession.class))).thenAnswer(inv -> inv.getArgument(0));

        ServiceSessionResponse res = sessionService.closeSession(100L);

        assertThat(res.getStatus()).isEqualTo(ServiceSessionStatus.CLOSED);
        verify(stompEventPublisher, times(2)).publishAfterCommit(anyString(), any());
    }

    @Test
    @DisplayName("UTCID02 (TC-F018-02) - Closing already CLOSED session throws SESSION_ALREADY_CLOSED")
    void closeSession_AlreadyClosed_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession session = new ServiceSession(); session.setId(100L); session.setStatus(ServiceSessionStatus.CLOSED);
        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> sessionService.closeSession(100L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("SESSION_ALREADY_CLOSED");
    }

    @Test
    @DisplayName("UTCID03 (TC-F018-03) - TABLE_ACCOUNT closing another table throws TABLE_NOT_ASSIGNED")
    void closeSession_TableAccountWrongTable_Throws() {
        mockAuth(2L, UserRole.TABLE_ACCOUNT, 99L);
        RestaurantTable table = new RestaurantTable(); table.setId(10L);
        ServiceSession session = new ServiceSession();
        session.setId(100L); session.setStatus(ServiceSessionStatus.ACTIVE); session.setTable(table);
        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> sessionService.closeSession(100L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("TABLE_NOT_ASSIGNED");
    }

    @Test
    @DisplayName("UTCID04 (TC-F018-04) - Session with active orders throws SESSION_CANNOT_CLOSE_WITHOUT_BILL")
    void closeSession_HasNonCancelledOrders_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession session = new ServiceSession(); session.setId(100L); session.setStatus(ServiceSessionStatus.ACTIVE);
        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(session));
        when(orderRepository.existsByServiceSessionIdAndStatusNot(100L, OrderStatus.CANCELLED)).thenReturn(true);

        assertThatThrownBy(() -> sessionService.closeSession(100L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("SESSION_CANNOT_CLOSE_WITHOUT_BILL");
    }

    @Test
    @DisplayName("UTCID05 (TC-F018-05) - Session with COMPLETED order without bill throws (NEED CONFIRMATION)")
    void closeSession_CompletedOrderWithoutBill_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession session = new ServiceSession(); session.setId(100L); session.setStatus(ServiceSessionStatus.ACTIVE);
        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(session));
        when(orderRepository.existsByServiceSessionIdAndStatusNot(100L, OrderStatus.CANCELLED)).thenReturn(true);

        assertThatThrownBy(() -> sessionService.closeSession(100L))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("SESSION_CANNOT_CLOSE_WITHOUT_BILL");
    }

    @Test
    @DisplayName("UTCID01 (TC-F019-01) - Transfer ACTIVE session to empty active target table")
    void transferTable_Valid_TransfersAndEmitsEvent() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        RestaurantTable fromTable = new RestaurantTable(); fromTable.setId(1L); fromTable.setTableCode("T01");
        RestaurantTable toTable = new RestaurantTable(); toTable.setId(2L); toTable.setTableCode("T02"); toTable.setIsActive(true);
        ServiceSession session = new ServiceSession();
        session.setId(100L); session.setStatus(ServiceSessionStatus.ACTIVE); session.setTable(fromTable);
        User staff = new User(); staff.setId(1L);

        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(session));
        when(tableRepository.findById(2L)).thenReturn(Optional.of(toTable));
        when(userRepository.findByTableId(2L)).thenReturn(Optional.empty());
        when(sessionRepository.existsByTableIdAndStatus(2L, ServiceSessionStatus.ACTIVE)).thenReturn(false);
        when(userRepository.findById(1L)).thenReturn(Optional.of(staff));
        when(sessionRepository.save(any(ServiceSession.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transferHistoryRepository.save(any(TableTransferHistory.class))).thenAnswer(inv -> {
            TableTransferHistory h = inv.getArgument(0); h.setId(55L); return h;
        });

        ServiceSessionResponse res = sessionService.transferTable(100L, TransferTableRequest.builder().toTableId(2L).build());

        assertThat(res.getTableId()).isEqualTo(2L);
        verify(transferHistoryRepository).save(any(TableTransferHistory.class));
        verify(stompEventPublisher).publishAfterCommit(eq("/topic/tables"), any(TableTransferEvent.class));
    }

    @Test
    @DisplayName("UTCID02 (TC-F019-02) - Transfer CLOSED session throws SESSION_NOT_ACTIVE")
    void transferTable_ClosedSession_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        ServiceSession session = new ServiceSession(); session.setId(100L); session.setStatus(ServiceSessionStatus.CLOSED);
        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> sessionService.transferTable(100L, TransferTableRequest.builder().toTableId(2L).build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("SESSION_NOT_ACTIVE");
    }

    @Test
    @DisplayName("UTCID03 (TC-F019-03) - Transfer to same table throws TRANSFER_SAME_TABLE")
    void transferTable_SameTable_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        RestaurantTable fromTable = new RestaurantTable(); fromTable.setId(1L);
        ServiceSession session = new ServiceSession();
        session.setId(100L); session.setStatus(ServiceSessionStatus.ACTIVE); session.setTable(fromTable);
        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> sessionService.transferTable(100L, TransferTableRequest.builder().toTableId(1L).build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("TRANSFER_SAME_TABLE");
    }

    @Test
    @DisplayName("UTCID04 (TC-F019-04) - Target table occupied throws TARGET_TABLE_OCCUPIED")
    void transferTable_TargetOccupied_Throws() {
        mockAuth(1L, UserRole.SERVICE_STAFF, null);
        RestaurantTable fromTable = new RestaurantTable(); fromTable.setId(1L);
        RestaurantTable toTable = new RestaurantTable(); toTable.setId(2L); toTable.setIsActive(true);
        ServiceSession session = new ServiceSession();
        session.setId(100L); session.setStatus(ServiceSessionStatus.ACTIVE); session.setTable(fromTable);

        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(session));
        when(tableRepository.findById(2L)).thenReturn(Optional.of(toTable));
        when(userRepository.findByTableId(2L)).thenReturn(Optional.empty());
        when(sessionRepository.existsByTableIdAndStatus(2L, ServiceSessionStatus.ACTIVE)).thenReturn(true);

        assertThatThrownBy(() -> sessionService.transferTable(100L, TransferTableRequest.builder().toTableId(2L).build()))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("TARGET_TABLE_OCCUPIED");
    }

    @Test
    @DisplayName("UTCID05 (TC-F019-05) - TABLE_ACCOUNT calling transferTable in service currently not blocked (NEED CONFIRMATION)")
    void transferTable_TableAccountInService_CurrentlyAllowed() {
        mockAuth(2L, UserRole.TABLE_ACCOUNT, 1L);
        RestaurantTable fromTable = new RestaurantTable(); fromTable.setId(1L);
        RestaurantTable toTable = new RestaurantTable(); toTable.setId(2L); toTable.setIsActive(true);
        ServiceSession session = new ServiceSession();
        session.setId(100L); session.setStatus(ServiceSessionStatus.ACTIVE); session.setTable(fromTable);
        User tablet = new User(); tablet.setId(2L);

        when(sessionRepository.findByIdWithDetails(100L)).thenReturn(Optional.of(session));
        when(tableRepository.findById(2L)).thenReturn(Optional.of(toTable));
        when(userRepository.findByTableId(2L)).thenReturn(Optional.empty());
        when(sessionRepository.existsByTableIdAndStatus(2L, ServiceSessionStatus.ACTIVE)).thenReturn(false);
        when(userRepository.findById(2L)).thenReturn(Optional.of(tablet));
        when(sessionRepository.save(any(ServiceSession.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transferHistoryRepository.save(any(TableTransferHistory.class))).thenAnswer(inv -> {
            TableTransferHistory h = inv.getArgument(0); h.setId(56L); return h;
        });

        ServiceSessionResponse res = sessionService.transferTable(100L, TransferTableRequest.builder().toTableId(2L).build());

        assertThat(res.getTableId()).isEqualTo(2L);
    }
}
