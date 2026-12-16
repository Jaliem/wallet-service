package com.jaliem.notification;

import java.math.BigDecimal;
import java.time.Instant;

/** Mirror of the wallet-service event. Kept as its own class so the two services share a contract, not code. */
public record TransferCompletedMessage(Long transferId, Long fromWalletId, Long toWalletId, BigDecimal amount, Instant occurredAt) {}
