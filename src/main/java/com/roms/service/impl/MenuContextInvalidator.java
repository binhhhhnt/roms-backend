package com.roms.service.impl;

import com.roms.service.MenuContextCacheService;
import com.roms.websocket.StompDestinations;
import com.roms.websocket.StompEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Component
public class MenuContextInvalidator {
    private final MenuContextCacheService cache;
    private final StompEventPublisher stompEventPublisher;

    public MenuContextInvalidator(MenuContextCacheService cache) {
        this(cache, null);
    }

    @Autowired
    public MenuContextInvalidator(MenuContextCacheService cache,
                                  @Autowired(required = false) StompEventPublisher stompEventPublisher) {
        this.cache = cache;
        this.stompEventPublisher = stompEventPublisher;
    }

    public void afterCommit() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException("Catalog invalidation requires an active transaction");
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {
                CompletableFuture.runAsync(cache::invalidateMenuContext);
            }
        });
        if (stompEventPublisher != null) {
            stompEventPublisher.publishAfterCommit(StompDestinations.TOPIC_MENU, Map.of(
                    "type", "MENU_CATALOG_UPDATED"
            ));
        }
    }
}
