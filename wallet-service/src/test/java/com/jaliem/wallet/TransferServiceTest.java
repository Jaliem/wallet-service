package com.jaliem.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

class TransferServiceTest {

    WalletRepository wallets = mock(WalletRepository.class);
    TransferRepository transfers = mock(TransferRepository.class);
    ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
    TransferService service = new TransferService(wallets, transfers, events);

    Wallet a = wallet(1L, "100.00");
    Wallet b = wallet(2L, "0.00");

    @BeforeEach
    void setUp() {
        when(wallets.lockAllById(List.of(1L, 2L))).thenReturn(List.of(a, b));
        when(transfers.findByIdempotencyKey(any())).thenReturn(Optional.empty());
        when(transfers.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void movesMoneyAndPublishesEvent() {
        service.transfer("k1", 1L, 2L, new BigDecimal("40.00"));

        assertThat(a.getBalance()).isEqualByComparingTo("60.00");
        assertThat(b.getBalance()).isEqualByComparingTo("40.00");
        verify(events).publishEvent(any(TransferCompleted.class));
    }

    @Test
    void rejectsWhenBalanceTooLow() {
        assertThatThrownBy(() -> service.transfer("k1", 1L, 2L, new BigDecimal("100.01")))
                .isInstanceOf(InsufficientFundsException.class);

        assertThat(a.getBalance()).isEqualByComparingTo("100.00");
        verify(transfers, never()).save(any());
        verify(events, never()).publishEvent(any());
    }

    @Test
    void rejectsSameWalletAndNonPositiveAmount() {
        assertThatThrownBy(() -> service.transfer("k1", 1L, 1L, BigDecimal.TEN))
                .isInstanceOf(InvalidTransferException.class);
        assertThatThrownBy(() -> service.transfer("k1", 1L, 2L, BigDecimal.ZERO))
                .isInstanceOf(InvalidTransferException.class);
    }

    @Test
    void rejectsUnknownWallet() {
        when(wallets.lockAllById(List.of(1L, 2L))).thenReturn(List.of(a));

        assertThatThrownBy(() -> service.transfer("k1", 1L, 2L, BigDecimal.TEN))
                .isInstanceOf(WalletNotFoundException.class);
    }

    @Test
    void replayWithSameKeyReturnsOriginalAndMovesNothing() {
        Transfer original = new Transfer("k1", 1L, 2L, new BigDecimal("40.00"));
        when(transfers.findByIdempotencyKey("k1")).thenReturn(Optional.of(original));

        Transfer result = service.transfer("k1", 1L, 2L, new BigDecimal("40.00"));

        assertThat(result).isSameAs(original);
        assertThat(a.getBalance()).isEqualByComparingTo("100.00");
        verify(events, never()).publishEvent(any());
    }

    @Test
    void reusingKeyForDifferentRequestIsAConflict() {
        when(transfers.findByIdempotencyKey("k1"))
                .thenReturn(Optional.of(new Transfer("k1", 1L, 2L, new BigDecimal("40.00"))));

        assertThatThrownBy(() -> service.transfer("k1", 1L, 2L, new BigDecimal("50.00")))
                .isInstanceOf(IdempotencyConflictException.class);
    }

    private static Wallet wallet(Long id, String balance) {
        Wallet w = new Wallet("owner-" + id);
        ReflectionTestUtils.setField(w, "id", id);
        ReflectionTestUtils.setField(w, "balance", new BigDecimal(balance));
        return w;
    }
}
