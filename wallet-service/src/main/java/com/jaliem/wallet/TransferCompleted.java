package com.jaliem.wallet;

import java.math.BigDecimal;
import java.time.Instant;

/** Event published to RabbitMQ after a transfer commits. */
public record TransferCompleted(Long transferId, Long fromWalletId, Long toWalletId, BigDecimal amount, Instant occurredAt) {}
