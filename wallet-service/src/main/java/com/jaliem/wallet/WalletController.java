package com.jaliem.wallet;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class WalletController {

    record CreateWallet(@NotBlank String ownerName) {}
    record TopUp(@NotNull @Positive BigDecimal amount) {}
    record TransferRequest(@NotNull Long fromWalletId, @NotNull Long toWalletId, @NotNull @Positive BigDecimal amount) {}
    record WalletView(Long id, String ownerName, BigDecimal balance) {
        static WalletView of(Wallet w) { return new WalletView(w.getId(), w.getOwnerName(), w.getBalance()); }
    }
    record TransferView(Long id, Long fromWalletId, Long toWalletId, BigDecimal amount) {
        static TransferView of(Transfer t) { return new TransferView(t.getId(), t.getFromWalletId(), t.getToWalletId(), t.getAmount()); }
    }

    private final TransferService service;

    public WalletController(TransferService service) {
        this.service = service;
    }

    @PostMapping("/wallets")
    @ResponseStatus(HttpStatus.CREATED)
    WalletView create(@Valid @RequestBody CreateWallet body) {
        return WalletView.of(service.createWallet(body.ownerName()));
    }

    @GetMapping("/wallets/{id}")
    WalletView get(@PathVariable Long id) {
        return WalletView.of(service.getWallet(id));
    }

    @PostMapping("/wallets/{id}/topup")
    WalletView topUp(@PathVariable Long id, @Valid @RequestBody TopUp body) {
        return WalletView.of(service.topUp(id, body.amount()));
    }

    @PostMapping("/transfers")
    TransferView transfer(@RequestHeader("Idempotency-Key") @NotBlank @Size(max = 64) String key,
                          @Valid @RequestBody TransferRequest body) {
        return TransferView.of(service.transfer(key, body.fromWalletId(), body.toWalletId(), body.amount()));
    }
}
