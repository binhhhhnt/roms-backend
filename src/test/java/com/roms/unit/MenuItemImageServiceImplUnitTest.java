package com.roms.unit;

import com.roms.dto.response.MenuItemImageResponse;
import com.roms.entity.MenuItem;
import com.roms.entity.MenuItemImage;
import com.roms.enums.UserRole;
import com.roms.exception.ForbiddenException;
import com.roms.exception.ValidationException;
import com.roms.integration.CloudinaryClientAdapter;
import com.roms.mapper.MenuItemImageMapper;
import com.roms.repository.MenuItemImageRepository;
import com.roms.repository.MenuItemRepository;
import com.roms.security.UserPrincipal;
import com.roms.service.impl.MenuContextInvalidator;
import com.roms.service.impl.MenuItemImageServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MenuItemImageServiceImplUnitTest {

    @Mock private MenuItemRepository menuItemRepository;
    @Mock private MenuItemImageRepository menuItemImageRepository;
    @Mock private CloudinaryClientAdapter cloudinaryClientAdapter;
    @Mock private MenuContextInvalidator menuContextInvalidator;

    private MenuItemImageServiceImpl imageService;

    @BeforeEach
    void setUp() {
        imageService = new MenuItemImageServiceImpl(
                menuItemRepository, menuItemImageRepository, cloudinaryClientAdapter,
                new MenuItemImageMapper(), menuContextInvalidator
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void mockAuth(UserRole role) {
        UserPrincipal p = UserPrincipal.builder().id(1L).username("u1").role(role).active(true).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities())
        );
    }

    @Test
    @DisplayName("UTCID01 (TC-F025-01) - OWNER uploads valid PNG under active TX sync")
    void uploadImage_ValidPng_UploadsAndInvalidates() {
        mockAuth(UserRole.OWNER);
        TransactionSynchronizationManager.initSynchronization();
        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2};
        MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", png);
        MenuItem item = new MenuItem(); item.setId(1L);

        when(menuItemRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(item));
        when(menuItemImageRepository.saveAndFlush(any(MenuItemImage.class))).thenAnswer(inv -> {
            MenuItemImage img = inv.getArgument(0);
            if (img.getId() == null) img.setId(50L);
            return img;
        });
        when(cloudinaryClientAdapter.upload(any(), eq("roms/menu-items/1/images/50")))
                .thenReturn("https://res.cloudinary.com/demo/image/upload/v1/50.png");

        MenuItemImageResponse res = imageService.uploadImage(1L, file, 0);

        assertThat(res.getImageUrl()).contains("50.png");
        verify(menuContextInvalidator).afterCommit();
    }

    @Test
    @DisplayName("UTCID02 (TC-F025-02) - Non-owner throws ForbiddenException")
    void uploadImage_NonOwner_ThrowsForbidden() {
        mockAuth(UserRole.SERVICE_STAFF);
        MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", new byte[]{1});
        assertThatThrownBy(() -> imageService.uploadImage(1L, file, 0)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    @DisplayName("UTCID03 (TC-F025-03) - Spoofed MIME type throws ValidationException")
    void uploadImage_SpoofedMime_ThrowsValidation() {
        mockAuth(UserRole.OWNER);
        byte[] png = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        MockMultipartFile file = new MockMultipartFile("file", "fake.jpg", "image/jpeg", png);
        assertThatThrownBy(() -> imageService.uploadImage(1L, file, 0)).isInstanceOf(ValidationException.class);
    }

    @Test
    @DisplayName("UTCID04 (TC-F025-04) - Boundary: 5MB + 1 byte throws ValidationException")
    void uploadImage_Over5Mb_ThrowsValidation() {
        mockAuth(UserRole.OWNER);
        byte[] oversized = new byte[5 * 1024 * 1024 + 1];
        MockMultipartFile file = new MockMultipartFile("file", "big.png", "image/png", oversized);
        assertThatThrownBy(() -> imageService.uploadImage(1L, file, 0)).isInstanceOf(ValidationException.class);
    }
}
