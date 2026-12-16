package com.jaliem.wallet;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferService {

    private final WalletRepository wallets;
    private final TransferRepository transfers;
    private final ApplicationEventPublisher events;

    public TransferService(WalletRepository wallets, TransferRepository transfers, ApplicationEventPublisher events) {
        this.wallets = wallets;
        this.transfers = transfers;
        this.events = events;
    }

    @Transactional
    public Wallet createWallet(String ownerName) {
        return wallets.save(new Wallet(ownerName));
    }

    @Transactional
    public Wallet topUp(Long walletId, BigDecimal amount) {
        requirePositive(amount);
        Wallet wallet = wallets.lockAllById(List.of(walletId)).stream().findFirst()
                .orElseThrow(WalletNotFoundException::new);
        wallet.credit(amount);
        return wallet;
    }

    /**
     * Moves money between two wallets in one DB transaction.
     * Locks both wallets first (ordered by id), then checks the idempotency key, so two concurrent
     * requests with the same key serialize and the second one sees the first one's committed row.
     */
    @Transactional
    public Transfer transfer(String idempotencyKey, Long fromId, Long toId, BigDecimal amount) {
        requirePositive(amount);
        if (fromId.equals(toId)) {
            throw new InvalidTransferException("Cannot transfer to the same wallet");
        }

        List<Wallet> locked = wallets.lockAllById(List.of(fromId, toId));
        if (locked.size() != 2) {
            throw new WalletNotFoundException();
        }

        var existing = transfers.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            if (!existing.get().sameRequest(fromId, toId, amount)) {
                throw new IdempotencyConflictException();
            }
            return existing.get();
        }

        Wallet from = locked.stream().filter(w -> w.getId().equals(fromId)).findFirst().orElseThrow();
        Wallet to = locked.stream().filter(w -> w.getId().equals(toId)).findFirst().orElseThrow();
        from.debit(amount);
        to.credit(amount);

        Transfer saved = transfers.save(new Transfer(idempotencyKey, fromId, toId, amount));
        events.publishEvent(new TransferCompleted(saved.getId(), fromId, toId, amount, Instant.now()));
        return saved;
    }

    @Transactional(readOnly = true)
    public Wallet getWallet(Long id) {
        return wallets.findById(id).orElseThrow(WalletNotFoundException::new);
    }

    private static void requirePositive(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidTransferException("Amount must be greater than zero");
        }
    }
}
